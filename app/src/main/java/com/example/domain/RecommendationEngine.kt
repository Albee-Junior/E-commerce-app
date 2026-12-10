package com.example.domain

import com.example.data.local.ProductEntity
import com.example.data.local.UserActivityEntity

data class RecommendedProduct(
    val product: ProductEntity,
    val matchScore: Int,
    val reason: String
)

object RecommendationEngine {

    private val complementaryPairs = mapOf(
        "Audio" to setOf("Wearables", "Home Tech", "Accessories"),
        "Wearables" to setOf("Footwear", "Audio", "Apparel"),
        "Footwear" to setOf("Apparel", "Wearables"),
        "Apparel" to setOf("Footwear", "Accessories"),
        "Home Tech" to setOf("Audio", "Accessories"),
        "Accessories" to setOf("Audio", "Wearables")
    )

    fun rankPersonalized(
        products: List<ProductEntity>,
        activities: List<UserActivityEntity>,
        cartProductIds: Set<String> = emptySet(),
        limit: Int = 8
    ): List<RecommendedProduct> {
        if (products.isEmpty()) return emptyList()

        if (activities.isEmpty()) {
            return products
                .sortedWith(compareByDescending<ProductEntity> { it.isFeatured }.thenByDescending { it.rating })
                .take(limit)
                .mapIndexed { idx, p ->
                    val score = (97 - idx * 2).coerceIn(82, 99)
                    val reason = if (p.isFeatured) "Editor's Pick • ${p.rating}★" else "Trending in ${p.category}"
                    RecommendedProduct(p, score, reason)
                }
        }

        val categoryWeights = mutableMapOf<String, Double>()
        val tagWeights = mutableMapOf<String, Double>()
        val directProductWeights = mutableMapOf<String, Double>()

        activities.forEachIndexed { index, activity ->
            val recencyMultiplier = 1.0 / (1.0 + index * 0.12)
            val weighted = activity.weight * recencyMultiplier
            categoryWeights[activity.category] = (categoryWeights[activity.category] ?: 0.0) + weighted
            directProductWeights[activity.productId] = (directProductWeights[activity.productId] ?: 0.0) + weighted
            products.firstOrNull { it.id == activity.productId }?.tagsCsv?.split(",")?.forEach { tag ->
                val cleanTag = tag.trim().lowercase()
                if (cleanTag.isNotEmpty()) {
                    tagWeights[cleanTag] = (tagWeights[cleanTag] ?: 0.0) + weighted * 0.6
                }
            }
        }

        val topCategory = categoryWeights.maxByOrNull { it.value }?.key
        val cartCategories = products.filter { it.id in cartProductIds }.map { it.category }.toSet()

        val scored = products.map { product ->
            var rawScore = product.rating * 8.0 + if (product.isFeatured) 6.0 else 0.0
            val catScore = categoryWeights[product.category] ?: 0.0
            rawScore += catScore * 4.5

            val tags = product.tagsCsv.split(",").map { it.trim().lowercase() }
            val tagAffinity = tags.sumOf { tagWeights[it] ?: 0.0 }
            rawScore += tagAffinity * 3.0

            val isComplementaryToCart = cartCategories.any { complementaryPairs[it]?.contains(product.category) == true }
            if (isComplementaryToCart && product.id !in cartProductIds) {
                rawScore += 14.0
            }

            if (product.id in cartProductIds) {
                rawScore -= 25.0 // Prefer recommending items not already in cart
            }

            val reason = when {
                isComplementaryToCart && product.id !in cartProductIds ->
                    "Pairs with your bag"
                topCategory != null && product.category == topCategory ->
                    "Because you like $topCategory"
                tagAffinity > 1.5 ->
                    "Matches your style"
                (directProductWeights[product.id] ?: 0.0) > 0 ->
                    "Recently viewed"
                product.originalPrice != null ->
                    "Member drop • Save"
                else ->
                    "Top rated in ${product.category}"
            }

            product to Pair(rawScore, reason)
        }

        val maxRaw = scored.maxOfOrNull { it.second.first }?.coerceAtLeast(1.0) ?: 100.0
        return scored
            .sortedByDescending { it.second.first }
            .take(limit)
            .map { (product, pair) ->
                val normalized = ((pair.first / maxRaw) * 20.0 + 78.0).toInt().coerceIn(76, 99)
                RecommendedProduct(product, normalized, pair.second)
            }
    }
}
