package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.TenantEntity
import com.example.ui.CatalogSort
import com.example.ui.PriceRangeFilter
import com.example.ui.components.ProductCard

@Composable
fun CategoriesScreen(
    products: List<ProductEntity>,
    tenants: List<TenantEntity>,
    selectedCategory: String,
    selectedTenantId: String,
    selectedPriceRange: PriceRangeFilter,
    searchQuery: String,
    sortOption: CatalogSort,
    wishlistIds: Set<String>,
    currencyCode: String,
    onCategorySelected: (String) -> Unit,
    onTenantSelected: (String) -> Unit,
    onPriceRangeSelected: (PriceRangeFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortChange: (CatalogSort) -> Unit,
    onProductClick: (String) -> Unit,
    onToggleWishlist: (ProductEntity) -> Unit,
    onQuickAdd: (ProductEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct()
    }
    val activeTenants = remember(tenants) {
        tenants.filter { it.status == "ACTIVE" }
    }

    val filtered = remember(products, selectedCategory, selectedTenantId, selectedPriceRange, searchQuery, sortOption) {
        val base = products.filter { product ->
            val catMatch = selectedCategory == "All" || product.category.equals(selectedCategory, ignoreCase = true)
            val tenantMatch = selectedTenantId == "ALL" || product.tenantId == selectedTenantId
            val priceMatch = when (selectedPriceRange) {
                PriceRangeFilter.ALL -> true
                PriceRangeFilter.UNDER_150 -> product.price < 150.0
                PriceRangeFilter.MID_150_350 -> product.price in 150.0..350.0
                PriceRangeFilter.LUXURY_350_PLUS -> product.price > 350.0
            }
            val q = searchQuery.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                product.name.lowercase().contains(q) ||
                product.brand.lowercase().contains(q) ||
                product.category.lowercase().contains(q) ||
                product.tagsCsv.lowercase().contains(q)
            catMatch && tenantMatch && priceMatch && queryMatch
        }
        when (sortOption) {
            CatalogSort.RECOMMENDED -> base.sortedByDescending { it.isFeatured }
            CatalogSort.PRICE_ASC -> base.sortedBy { it.price }
            CatalogSort.PRICE_DESC -> base.sortedByDescending { it.price }
            CatalogSort.TOP_RATED -> base.sortedByDescending { it.rating }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = "EXPLORE CATALOG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Categories & Collections",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search products, materials, tags...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("categories_search_input")
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    val count = if (cat == "All") products.size else products.count { it.category == cat }
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onCategorySelected(cat) },
                        label = { Text("$cat ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("category_chip_$cat")
                    )
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CatalogSort.entries) { sort ->
                    val selected = sort == sortOption
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSortChange(sort) }
                            .testTag("sort_chip_${sort.name}"),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = sort.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (activeTenants.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedTenantId == "ALL",
                            onClick = { onTenantSelected("ALL") },
                            label = { Text("All Stores") },
                            modifier = Modifier.testTag("store_filter_all")
                        )
                    }
                    items(activeTenants, key = { it.id }) { tenant ->
                        FilterChip(
                            selected = selectedTenantId == tenant.id,
                            onClick = { onTenantSelected(tenant.id) },
                            label = { Text(tenant.storeName) },
                            modifier = Modifier.testTag("store_filter_${tenant.id}")
                        )
                    }
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PriceRangeFilter.entries) { range ->
                    FilterChip(
                        selected = selectedPriceRange == range,
                        onClick = { onPriceRangeSelected(range) },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("price_filter_${range.name}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "No products found",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No matching items",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Try clearing your search or switching category",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered.chunked(2)) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { product ->
                        ProductCard(
                            product = product,
                            currencyCode = currencyCode,
                            isWishlisted = product.id in wishlistIds,
                            onToggleWishlist = { onToggleWishlist(product) },
                            onQuickAdd = { onQuickAdd(product) },
                            onClick = { onProductClick(product.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
