package com.inventory.management.devtools;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.exception.BusinessRuleException;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.InsufficientStockException;
import com.inventory.management.common.unit.UnitConverter;
import com.inventory.management.inventory.InventoryRepository;
import com.inventory.management.inventory.InventoryService;
import com.inventory.management.inventory.MovementType;
import com.inventory.management.inventory.StockMovementRepository;
import com.inventory.management.inventory.dto.StockChangeRequest;
import com.inventory.management.recipe.RecipeItem;
import com.inventory.management.recipe.RecipeRepository;
import com.inventory.management.sales.SaleRepository;
import com.inventory.management.sales.SaleService;
import com.inventory.management.sales.dto.CreateSaleRequest;
import com.inventory.management.sales.dto.SaleLineRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Development-only generator of realistic past sales for demand-forecasting work.
 * <p>
 * The simulation goes through the real {@link SaleService} and {@link InventoryService} (so stock rules, the
 * ledger chain and thresholds are exactly the production ones), day by day from the oldest to the newest day:
 * weekday pattern, slow trend, noise, occasional demand spikes, regular restocking and occasional stock-outs.
 * Afterwards the created rows are back-dated and flagged {@code sample = true} in one transaction. Because rows are
 * created in chronological order, ordering by time equals ordering by id and the ledger stays gap-free.
 */
@Service
@ConditionalOnProperty(prefix = "app.dev.sample-data", name = "enabled", havingValue = "true")
public class SampleSalesService {

    private static final Logger log = LoggerFactory.getLogger(SampleSalesService.class);

    private static final int DEFAULT_DAYS = 90;
    private static final double[] WEEKDAY_FACTOR = {0.85, 0.90, 0.95, 1.00, 1.25, 1.50, 1.30};
    private static final int[] SALE_HOURS = {9, 13, 17};
    private static final double STOCK_OUT_PROBABILITY = 0.05;
    private static final double SPIKE_PROBABILITY = 0.03;
    private static final String SALE_NOTE = "SAMPLE DATA";

    private final BusinessAccessService access;
    private final SaleService saleService;
    private final InventoryService inventoryService;
    private final RecipeRepository recipeRepository;
    private final InventoryRepository inventoryRepository;
    private final SaleRepository saleRepository;
    private final StockMovementRepository movementRepository;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Clock clock;

    public SampleSalesService(BusinessAccessService access, SaleService saleService, InventoryService inventoryService,
                              RecipeRepository recipeRepository, InventoryRepository inventoryRepository,
                              SaleRepository saleRepository, StockMovementRepository movementRepository,
                              JdbcTemplate jdbc, PlatformTransactionManager transactionManager, Clock clock) {
        this.access = access;
        this.saleService = saleService;
        this.inventoryService = inventoryService;
        this.recipeRepository = recipeRepository;
        this.inventoryRepository = inventoryRepository;
        this.saleRepository = saleRepository;
        this.movementRepository = movementRepository;
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    private record RecipePlan(Long recipeId, Map<Long, BigDecimal> perPortion) {
    }

    private record Stamp(Long id, Instant at) {
    }

    public SampleSalesResponse generate(Long businessId, Long userId, SampleSalesRequest request) {
        ZoneId zone = access.requireManager(businessId, userId).getBusiness().zoneId();
        int days = request.days() != null ? request.days() : DEFAULT_DAYS;
        if (saleRepository.existsByBusinessId(businessId)
                || movementRepository.countByBusinessIdAndMovementTypeNot(businessId, MovementType.INITIAL_STOCK) > 0) {
            throw new ConflictException("Sample sales can only be generated for a business without sales and without "
                    + "stock movements other than initial stock. Use a fresh business.");
        }
        List<RecipePlan> plans = loadPlans(businessId);
        if (plans.isEmpty()) {
            throw new BusinessRuleException("Create at least one active recipe with ingredients first");
        }

        Instant runStart = clock.instant();
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate firstDay = today.minusDays(days);
        Random random = new Random(request.seed() != null ? request.seed() : businessId);

        Map<Long, BigDecimal> baseNeed = new TreeMap<>();
        int[] basePortions = new int[plans.size()];
        for (int i = 0; i < plans.size(); i++) {
            basePortions[i] = 12 + (i * 7) % 18;
            for (var entry : plans.get(i).perPortion().entrySet()) {
                baseNeed.merge(entry.getKey(), entry.getValue().multiply(BigDecimal.valueOf(basePortions[i] * 1.2)),
                        BigDecimal::add);
            }
        }
        List<Long> inventoryIds = new ArrayList<>(baseNeed.keySet());

        List<Stamp> sales = new ArrayList<>();
        List<Stamp> otherMovements = new ArrayList<>();
        int unmet = 0;
        int stockOuts = 0;

        for (int day = 0; day < days; day++) {
            LocalDate date = firstDay.plusDays(day);
            Set<Long> soldOutToday = new HashSet<>();

            if (random.nextDouble() < STOCK_OUT_PROBABILITY) {
                Long victim = inventoryIds.get(random.nextInt(inventoryIds.size()));
                BigDecimal current = quantityOf(victim);
                if (current.signum() > 0) {
                    var movement = inventoryService.removeStock(businessId, victim, userId,
                            new StockChangeRequest(current, null, MovementType.WASTE, "SAMPLE: simulated stock-out"));
                    otherMovements.add(new Stamp(movement.id(), at(date, zone, 6, 0, 0)));
                    soldOutToday.add(victim);
                    stockOuts++;
                }
            }

            int k = 0;
            for (Long inventoryId : inventoryIds) {
                BigDecimal need = baseNeed.get(inventoryId);
                if (!soldOutToday.contains(inventoryId) && quantityOf(inventoryId).compareTo(need.multiply(BigDecimal.valueOf(1.5))) < 0) {
                    otherMovements.add(restock(businessId, userId, inventoryId, need.multiply(BigDecimal.valueOf(5)),
                            at(date, zone, 7, 0, k++)));
                }
            }

            int[] demand = new int[plans.size()];
            for (int i = 0; i < plans.size(); i++) {
                double weekday = WEEKDAY_FACTOR[date.getDayOfWeek().getValue() - 1];
                double trend = 1 + 0.003 * day;
                double noise = 0.85 + random.nextDouble() * 0.30;
                double spike = random.nextDouble() < SPIKE_PROBABILITY ? 2.5 : 1.0;
                demand[i] = (int) Math.round(basePortions[i] * weekday * trend * noise * spike);
            }

            for (int slot = 0; slot < SALE_HOURS.length; slot++) {
                for (int i = 0; i < plans.size(); i++) {
                    int portions = demand[i] / SALE_HOURS.length + (slot == SALE_HOURS.length - 1 ? demand[i] % SALE_HOURS.length : 0);
                    if (portions <= 0) {
                        continue;
                    }
                    RecipePlan plan = plans.get(i);
                    Instant restockAt = at(date, zone, SALE_HOURS[slot], i, 0);
                    for (var entry : plan.perPortion().entrySet()) {
                        BigDecimal required = entry.getValue().multiply(BigDecimal.valueOf(portions));
                        if (!soldOutToday.contains(entry.getKey()) && quantityOf(entry.getKey()).compareTo(required) < 0) {
                            otherMovements.add(restock(businessId, userId, entry.getKey(),
                                    required.multiply(BigDecimal.valueOf(3)), restockAt));
                        }
                    }
                    try {
                        var sale = saleService.recordSale(businessId, userId, new CreateSaleRequest(
                                List.of(new SaleLineRequest(plan.recipeId(), portions)), SALE_NOTE));
                        sales.add(new Stamp(sale.id(), at(date, zone, SALE_HOURS[slot], i, 30)));
                    } catch (InsufficientStockException e) {
                        unmet++;
                    }
                }
            }
        }

        backdate(businessId, runStart, firstDay, zone, sales, otherMovements);
        log.warn("Generated {} SAMPLE sales for business {} covering {} to {}", sales.size(), businessId, firstDay,
                today.minusDays(1));
        return new SampleSalesResponse(true, firstDay, today.minusDays(1), zone.getId(), days, sales.size(),
                otherMovements.size() - stockOuts, stockOuts, unmet);
    }

    private Stamp restock(Long businessId, Long userId, Long inventoryId, BigDecimal quantity, Instant at) {
        BigDecimal rounded = quantity.setScale(0, RoundingMode.CEILING).max(BigDecimal.ONE);
        var movement = inventoryService.addStock(businessId, inventoryId, userId,
                new StockChangeRequest(rounded, null, MovementType.PURCHASE, "SAMPLE: restock"));
        return new Stamp(movement.id(), at);
    }

    private BigDecimal quantityOf(Long inventoryId) {
        return inventoryRepository.findById(inventoryId).orElseThrow().getCurrentQuantity();
    }

    private static Instant at(LocalDate date, ZoneId zone, int hour, int minuteOffset, int secondOffset) {
        return date.atTime(hour, 0).atZone(zone).toInstant().plusSeconds(minuteOffset * 60L + secondOffset);
    }

    private List<RecipePlan> loadPlans(Long businessId) {
        return tx.execute(status -> recipeRepository.findPage(businessId, true, Pageable.unpaged()).getContent().stream()
                .sorted(Comparator.comparing(recipe -> recipe.getId()))
                .filter(recipe -> !recipe.getItems().isEmpty())
                .map(recipe -> {
                    Map<Long, BigDecimal> perPortion = new LinkedHashMap<>();
                    for (RecipeItem item : recipe.getItems()) {
                        perPortion.merge(item.getInventory().getId(), UnitConverter.convert(item.getQuantity(),
                                item.getUnit(), item.getInventory().getUnit()), BigDecimal::add);
                    }
                    return new RecipePlan(recipe.getId(), perPortion);
                }).toList());
    }

    /** Rewrites timestamps and flags the generated rows; discards alerts raised while generating. */
    private void backdate(Long businessId, Instant runStart, LocalDate firstDay, ZoneId zone, List<Stamp> sales,
                          List<Stamp> otherMovements) {
        Instant initialAt = firstDay.atStartOfDay(zone).toInstant().minusSeconds(3600);
        tx.executeWithoutResult(status -> {
            jdbc.batchUpdate("update sale set created_at = ?, sample = true where id = ? and business_id = ?",
                    sales.stream().map(s -> new Object[]{utc(s.at()), s.id(), businessId}).toList());
            jdbc.batchUpdate("update stock_movement set created_at = ?, sample = true where reference_id = ? "
                            + "and movement_type = 'SALE' and business_id = ?",
                    sales.stream().map(s -> new Object[]{utc(s.at()), s.id(), businessId}).toList());
            jdbc.batchUpdate("update stock_movement set created_at = ?, sample = true where id = ? and business_id = ?",
                    otherMovements.stream().map(s -> new Object[]{utc(s.at()), s.id(), businessId}).toList());
            jdbc.update("update stock_movement set created_at = ? where business_id = ? and movement_type = 'INITIAL_STOCK'",
                    utc(initialAt), businessId);
            jdbc.update("update inventory set created_at = ? where business_id = ?", utc(initialAt), businessId);
            jdbc.update("delete from notification where business_id = ? and created_at >= ?", businessId, utc(runStart));
        });
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
