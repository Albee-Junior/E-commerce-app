import React from 'react';
import { Heart, Plus, Star } from 'lucide-react';
import { Product } from '../types';
import { formatMoney } from '../data/seedData';
import { useVerve } from '../context/VerveContext';

interface ProductCardProps {
  product: Product;
  matchScore?: number;
  reason?: string;
}

export const ProductCard: React.FC<ProductCardProps> = ({ product, matchScore, reason }) => {
  const { openProduct, toggleWishlist, wishlistIds, addToCart, settings } = useVerve();
  const isSaved = wishlistIds.includes(product.id);

  return (
    <article className="group flex flex-col rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface overflow-hidden transition-all duration-200 hover:border-alabaster-primary/60 dark:hover:border-obsidian-primary/60 hover:shadow-editorial">
      <div className="relative aspect-[4/3] overflow-hidden bg-alabaster-variant dark:bg-obsidian-variant">
        <button
          type="button"
          onClick={() => openProduct(product.id)}
          className="w-full h-full block focus:outline-none"
        >
          <img
            src={product.imageUrl}
            alt={product.name}
            loading="lazy"
            className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
          />
        </button>

        {matchScore !== undefined && (
          <span className="absolute top-2.5 left-2.5 px-2.5 py-1 rounded-full text-[11px] font-bold bg-obsidian-bg/85 text-obsidian-secondary backdrop-blur-md border border-obsidian-secondary/30">
            {matchScore}% Match
          </span>
        )}

        {matchScore === undefined && product.originalPrice && (
          <span className="absolute top-2.5 left-2.5 px-2.5 py-1 rounded-full text-[11px] font-bold bg-alabaster-primary dark:bg-obsidian-primary text-white">
            Save {Math.round(((product.originalPrice - product.price) / product.originalPrice) * 100)}%
          </span>
        )}

        <button
          type="button"
          onClick={() => toggleWishlist(product.id)}
          aria-label={isSaved ? 'Remove from wishlist' : 'Save to wishlist'}
          className="absolute top-2 right-2 w-10 h-10 rounded-full flex items-center justify-center bg-obsidian-bg/65 text-white backdrop-blur-md hover:bg-obsidian-bg transition-colors"
        >
          <Heart className={`w-4 h-4 ${isSaved ? 'fill-rose-500 text-rose-500' : ''}`} />
        </button>
      </div>

      <div className="p-3.5 sm:p-4 flex flex-col flex-1 gap-1.5">
        <div className="flex items-center justify-between gap-2 text-[11px] font-semibold uppercase tracking-wider text-alabaster-muted dark:text-obsidian-muted">
          <span className="truncate">{product.brand}</span>
          <span className="inline-flex items-center gap-0.5 text-amber-500 shrink-0">
            <Star className="w-3.5 h-3.5 fill-amber-500" />
            {product.rating.toFixed(1)}
          </span>
        </div>

        <button
          type="button"
          onClick={() => openProduct(product.id)}
          className="text-left font-bold text-sm sm:text-base leading-snug line-clamp-1 hover:text-alabaster-primary dark:hover:text-obsidian-primary transition-colors"
        >
          {product.name}
        </button>

        {reason && (
          <p className="text-[11px] text-alabaster-secondary dark:text-obsidian-secondary font-medium line-clamp-1">
            {reason}
          </p>
        )}

        <div className="mt-auto pt-2 flex items-center justify-between gap-2">
          <div className="flex items-baseline gap-1.5">
            <span className="font-extrabold text-base sm:text-lg">
              {formatMoney(product.price, settings.currency)}
            </span>
            {product.originalPrice && (
              <span className="text-xs line-through text-alabaster-muted dark:text-obsidian-muted">
                {formatMoney(product.originalPrice, settings.currency)}
              </span>
            )}
          </div>

          <button
            type="button"
            onClick={() => addToCart(product, product.colors[0] ?? 'Default', product.sizes[0] ?? 'One Size', 1)}
            disabled={product.stockCount <= 0}
            aria-label={`Add ${product.name} to bag`}
            className="min-w-[40px] min-h-[40px] px-3 rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold inline-flex items-center justify-center gap-1 hover:opacity-90 disabled:opacity-40 transition-opacity"
          >
            <Plus className="w-4 h-4" />
            <span className="hidden sm:inline">Add</span>
          </button>
        </div>
      </div>
    </article>
  );
};
