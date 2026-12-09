package com.inventory.management.recipe;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.recipe.dto.CreateRecipeRequest;
import com.inventory.management.recipe.dto.RecipeIngredientRequest;
import com.inventory.management.recipe.dto.RecipeResponse;
import com.inventory.management.recipe.dto.UpdateIngredientRequest;
import com.inventory.management.recipe.dto.UpdateRecipeRequest;
import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/recipes")
@Tag(name = "Recipes")
public class RecipeController {

    private final RecipeService recipeService;

    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a recipe with optional ingredients (MANAGER)")
    public RecipeResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                 @Valid @RequestBody CreateRecipeRequest request) {
        return recipeService.create(businessId, user.id(), request);
    }

    @GetMapping
    public PageResponse<RecipeResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                             @PathVariable Long businessId,
                                             @RequestParam(defaultValue = "false") boolean activeOnly,
                                             @ParameterObject @PageableDefault(size = 20, sort = "name",
                                                     direction = Sort.Direction.ASC) Pageable pageable) {
        return recipeService.list(businessId, user.id(), activeOnly, pageable);
    }

    @GetMapping("/{recipeId}")
    public RecipeResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                              @PathVariable Long recipeId) {
        return recipeService.get(businessId, recipeId, user.id());
    }

    @PutMapping("/{recipeId}")
    @Operation(summary = "Update recipe details (MANAGER)")
    public RecipeResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                 @PathVariable Long recipeId, @Valid @RequestBody UpdateRecipeRequest request) {
        return recipeService.update(businessId, recipeId, user.id(), request);
    }

    @DeleteMapping("/{recipeId}")
    @Operation(summary = "Delete a recipe; recipes with sales history are deactivated instead (MANAGER)")
    public ResponseEntity<Map<String, Object>> delete(@AuthenticationPrincipal AuthenticatedUser user,
                                                      @PathVariable Long businessId, @PathVariable Long recipeId) {
        boolean deleted = recipeService.delete(businessId, recipeId, user.id());
        return deleted ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(Map.of("archived", true,
                "message", "Recipe has sales history and was deactivated instead of deleted"));
    }

    @PostMapping("/{recipeId}/ingredients")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an ingredient (MANAGER)")
    public RecipeResponse addIngredient(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                        @PathVariable Long recipeId,
                                        @Valid @RequestBody RecipeIngredientRequest request) {
        return recipeService.addIngredient(businessId, recipeId, user.id(), request);
    }

    @PutMapping("/{recipeId}/ingredients/{itemId}")
    @Operation(summary = "Change an ingredient's quantity (MANAGER)")
    public RecipeResponse updateIngredient(@AuthenticationPrincipal AuthenticatedUser user,
                                           @PathVariable Long businessId, @PathVariable Long recipeId,
                                           @PathVariable Long itemId,
                                           @Valid @RequestBody UpdateIngredientRequest request) {
        return recipeService.updateIngredient(businessId, recipeId, itemId, user.id(), request);
    }

    @DeleteMapping("/{recipeId}/ingredients/{itemId}")
    @Operation(summary = "Remove an ingredient (MANAGER)")
    public RecipeResponse removeIngredient(@AuthenticationPrincipal AuthenticatedUser user,
                                           @PathVariable Long businessId, @PathVariable Long recipeId,
                                           @PathVariable Long itemId) {
        return recipeService.removeIngredient(businessId, recipeId, itemId, user.id());
    }
}
