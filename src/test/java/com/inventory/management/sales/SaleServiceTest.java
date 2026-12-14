package com.inventory.management.sales;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.exception.BusinessRuleException;
import com.inventory.management.common.exception.ForbiddenException;
import com.inventory.management.common.exception.InsufficientStockException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.inventory.InventoryLocker;
import com.inventory.management.inventory.StockLedger;
import com.inventory.management.inventory.StockMovementRepository;
import com.inventory.management.product.Product;
import com.inventory.management.recipe.Recipe;
import com.inventory.management.recipe.RecipeItem;
import com.inventory.management.recipe.RecipeRepository;
import com.inventory.management.sales.dto.CreateSaleRequest;
import com.inventory.management.sales.dto.SaleLineRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    private static final Long BUSINESS = 10L;
    private static final Long USER = 5L;

    @Mock SaleRepository saleRepository;
    @Mock RecipeRepository recipeRepository;
    @Mock StockMovementRepository movementRepository;
    @Mock InventoryLocker locker;
    @Mock StockLedger ledger;
    @Mock BusinessAccessService access;

    private SaleService service;
    private Inventory beans;
    private Inventory milk;
    private Recipe latte;

    @BeforeEach
    void setUp() {
        service = new SaleService(saleRepository, recipeRepository, movementRepository, locker, ledger, access,
                new SaleMapper(), java.time.Clock.systemUTC());
        beans = inventory(1L, "Coffee Beans", MeasurementUnit.G, "100");
        milk = inventory(2L, "Milk", MeasurementUnit.ML, "5000");
        latte = recipe(7L, "Latte", true, new RecipeItem(beans, new BigDecimal("18"), MeasurementUnit.G),
                new RecipeItem(milk, new BigDecimal("200"), MeasurementUnit.ML));
    }

    @Test
    void insufficientIngredientFailsBeforeAnyDeductionOrPersistence() {
        when(recipeRepository.findAllWithItems(eq(BUSINESS), anyCollection())).thenReturn(List.of(latte));
        when(locker.lock(eq(BUSINESS), anyCollection())).thenReturn(Map.of(1L, beans, 2L, milk));

        // 6 lattes need 108 g beans but only 100 g are available
        assertThatThrownBy(() -> service.recordSale(BUSINESS, USER, request(7L, 6)))
                .isInstanceOfSatisfying(InsufficientStockException.class, e -> {
                    assertThat(e.getShortages()).hasSize(1);
                    assertThat(e.getShortages().get(0).productName()).isEqualTo("Coffee Beans");
                    assertThat(e.getShortages().get(0).required()).isEqualByComparingTo("108");
                    assertThat(e.getShortages().get(0).available()).isEqualByComparingTo("100");
                });

        verify(saleRepository, never()).saveAndFlush(any());
        verifyNoInteractions(ledger);
    }

    @Test
    void unknownRecipeIsNotFound() {
        when(recipeRepository.findAllWithItems(eq(BUSINESS), anyCollection())).thenReturn(List.of());

        assertThatThrownBy(() -> service.recordSale(BUSINESS, USER, request(99L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(locker, ledger);
    }

    @Test
    void inactiveRecipeCannotBeSold() {
        Recipe inactive = recipe(8L, "Old Special", false,
                new RecipeItem(beans, new BigDecimal("10"), MeasurementUnit.G));
        when(recipeRepository.findAllWithItems(eq(BUSINESS), anyCollection())).thenReturn(List.of(inactive));

        assertThatThrownBy(() -> service.recordSale(BUSINESS, USER, request(8L, 1)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("inactive");
        verifyNoInteractions(locker, ledger);
    }

    @Test
    void nonMemberIsRejectedBeforeAnythingIsLoaded() {
        when(access.requireMember(BUSINESS, USER)).thenThrow(new ForbiddenException("no"));

        assertThatThrownBy(() -> service.recordSale(BUSINESS, USER, request(7L, 1)))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(recipeRepository, locker, ledger, saleRepository);
    }

    private static CreateSaleRequest request(Long recipeId, int quantity) {
        return new CreateSaleRequest(List.of(new SaleLineRequest(recipeId, quantity)), null);
    }

    private static Inventory inventory(Long id, String name, MeasurementUnit unit, String quantity) {
        Inventory inventory = new Inventory(BUSINESS, new Product(BUSINESS, name, null, null, unit), BigDecimal.ZERO);
        ReflectionTestUtils.setField(inventory, "id", id);
        ReflectionTestUtils.setField(inventory, "currentQuantity", new BigDecimal(quantity));
        return inventory;
    }

    private static Recipe recipe(Long id, String name, boolean active, RecipeItem... items) {
        Recipe recipe = new Recipe(BUSINESS, name, null, null);
        ReflectionTestUtils.setField(recipe, "id", id);
        recipe.setActive(active);
        for (RecipeItem item : items) {
            recipe.addItem(item);
        }
        return recipe;
    }
}
