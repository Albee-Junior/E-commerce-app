import React, { useState } from 'react';
import { ArrowLeft, Check, Heart, ShieldCheck, ShoppingBag, Star } from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { formatMoney } from '../data/seedData';

export const ProductDetailPage: React.FC = () => {
  const {
    routeParam,
    products,
    tenants,
    reviews,
    wishlistIds,
    toggleWishlist,
    addToCart,
    submitReview,
    goBack,
    navigate,
    settings
  } = useVerve();

  const product = products.find((p) => p.id === routeParam) ?? products[0];
  const tenant = tenants.find((t) => t.id === product?.tenantId);
  const productReviews = reviews.filter((r) => r.productId === product?.id);

  const [selectedColor, setSelectedColor] = useState(product?.colors[0] ?? 'Default');
  const [selectedSize, setSelectedSize] = useState(product?.sizes[0] ?? 'One Size');
  const [reviewRating, setReviewRating] = useState(5);
  const [reviewComment, setReviewComment] = useState('');

  if (!product) return null;

  const isSaved = wishlistIds.includes(product.id);

  return (
    <div className="space-y-8">
      <button
        type="button"
        onClick={goBack}
        className="min-h-[44px] inline-flex items-center gap-2 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted hover:text-alabaster-text dark:hover:text-obsidian-text"
      >
        <ArrowLeft className="w-4 h-4" />
        Back
      </button>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 sm:gap-10">
        {/* Product Image */}
        <div className="relative rounded-3xl overflow-hidden border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-variant dark:bg-obsidian-variant aspect-[4/3] lg:aspect-square">
          <img src={product.imageUrl} alt={product.name} className="w-full h-full object-cover" />
          <button
            type="button"
            onClick={() => toggleWishlist(product.id)}
            aria-label="Toggle wishlist"
            className="absolute top-4 right-4 w-12 h-12 rounded-full bg-obsidian-bg/70 text-white backdrop-blur-md flex items-center justify-center"
          >
            <Heart className={`w-5 h-5 ${isSaved ? 'fill-rose-500 text-rose-500' : ''}`} />
          </button>
        </div>

        {/* Product Info */}
        <div className="space-y-5">
          <div className="flex flex-wrap items-center gap-2">
            <span className="px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
              {product.category}
            </span>
            {tenant && (
              <span className="px-3 py-1 rounded-full text-xs font-semibold border border-alabaster-outline dark:border-obsidian-outline">
                Sold by {tenant.storeName}
              </span>
            )}
            <span className="inline-flex items-center gap-1 text-xs font-bold text-amber-500 ml-auto">
              <Star className="w-4 h-4 fill-amber-500" />
              {product.rating.toFixed(1)} ({product.reviewCount + productReviews.length} reviews)
            </span>
          </div>

          <div>
            <p className="text-xs font-mono uppercase tracking-widest text-alabaster-muted dark:text-obsidian-muted">
              {product.brand}
            </p>
            <h1 className="text-2xl sm:text-4xl font-extrabold tracking-tight mt-1">{product.name}</h1>
          </div>

          <div className="flex items-baseline gap-3">
            <span className="text-3xl font-extrabold">{formatMoney(product.price, settings.currency)}</span>
            {product.originalPrice && (
              <span className="text-lg line-through text-alabaster-muted dark:text-obsidian-muted">
                {formatMoney(product.originalPrice, settings.currency)}
              </span>
            )}
            <span
              className={`ml-auto text-xs font-bold px-2.5 py-1 rounded-lg ${
                product.stockCount > 5
                  ? 'bg-emerald-500/15 text-emerald-500'
                  : 'bg-amber-500/15 text-amber-500'
              }`}
            >
              {product.stockCount > 0 ? `${product.stockCount} in stock` : 'Sold Out'}
            </span>
          </div>

          <p className="text-sm sm:text-base text-alabaster-muted dark:text-obsidian-muted leading-relaxed">
            {product.description}
          </p>

          {/* Highlights */}
          <div className="flex flex-wrap gap-2">
            {product.highlights.map((h) => (
              <span
                key={h}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-alabaster-variant dark:bg-obsidian-variant"
              >
                <Check className="w-3.5 h-3.5 text-alabaster-secondary dark:text-obsidian-secondary" />
                {h}
              </span>
            ))}
          </div>

          {/* Colorway Selector */}
          <div className="space-y-2">
            <span className="text-xs font-bold uppercase tracking-wider text-alabaster-muted dark:text-obsidian-muted">
              Finish: {selectedColor}
            </span>
            <div className="flex flex-wrap gap-2">
              {product.colors.map((c) => (
                <button
                  key={c}
                  type="button"
                  onClick={() => setSelectedColor(c)}
                  className={`min-h-[42px] px-4 rounded-xl text-xs font-semibold border transition-colors ${
                    selectedColor === c
                      ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary'
                      : 'border-alabaster-outline dark:border-obsidian-outline'
                  }`}
                >
                  {c}
                </button>
              ))}
            </div>
          </div>

          {/* Size Selector */}
          <div className="space-y-2">
            <span className="text-xs font-bold uppercase tracking-wider text-alabaster-muted dark:text-obsidian-muted">
              Size: {selectedSize}
            </span>
            <div className="flex flex-wrap gap-2">
              {product.sizes.map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setSelectedSize(s)}
                  className={`min-h-[42px] px-4 rounded-xl text-xs font-semibold border transition-colors ${
                    selectedSize === s
                      ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary'
                      : 'border-alabaster-outline dark:border-obsidian-outline'
                  }`}
                >
                  {s}
                </button>
              ))}
            </div>
          </div>

          <div className="pt-2 flex gap-3">
            <button
              type="button"
              disabled={product.stockCount <= 0}
              onClick={() => addToCart(product, selectedColor, selectedSize, 1)}
              className="flex-1 min-h-[54px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold inline-flex items-center justify-center gap-2 hover:opacity-90 disabled:opacity-40 transition-opacity"
            >
              <ShoppingBag className="w-5 h-5" />
              Add to Bag
            </button>
            <button
              type="button"
              onClick={() => navigate('bag')}
              className="min-h-[54px] px-5 rounded-2xl border border-alabaster-outline dark:border-obsidian-outline font-bold text-sm"
            >
              View Bag
            </button>
          </div>

          <div className="flex items-center gap-2 text-xs text-alabaster-muted dark:text-obsidian-muted pt-1">
            <ShieldCheck className="w-4 h-4 text-alabaster-secondary dark:text-obsidian-secondary" />
            <span>Protected by Verve Admin Escrow • Stripe &amp; Mobile Money supported</span>
          </div>
        </div>
      </div>

      {/* Customer Reviews */}
      <section className="pt-4 border-t border-alabaster-outline dark:border-obsidian-outline space-y-5">
        <h2 className="text-xl font-extrabold">Verified Member Reviews</h2>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              submitReview(product.id, reviewRating, reviewComment);
              setReviewComment('');
            }}
            className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-3"
          >
            <p className="font-bold text-sm">Leave a Review</p>
            <div className="flex gap-1">
              {[1, 2, 3, 4, 5].map((star) => (
                <button
                  key={star}
                  type="button"
                  onClick={() => setReviewRating(star)}
                  className="p-1"
                  aria-label={`Rate ${star} stars`}
                >
                  <Star
                    className={`w-5 h-5 ${star <= reviewRating ? 'fill-amber-500 text-amber-500' : 'text-slate-500'}`}
                  />
                </button>
              ))}
            </div>
            <textarea
              rows={3}
              value={reviewComment}
              onChange={(e) => setReviewComment(e.target.value)}
              placeholder="Share build quality, sizing, or battery feedback..."
              className="w-full p-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm focus:outline-none focus:border-alabaster-primary dark:focus:border-obsidian-primary"
            />
            <button
              type="submit"
              className="w-full min-h-[44px] rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-sm font-bold"
            >
              Post Review
            </button>
          </form>

          <div className="lg:col-span-2 space-y-3">
            {productReviews.length === 0 ? (
              <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
                No reviews yet for this SKU. Be the first to review!
              </p>
            ) : (
              productReviews.map((rev) => (
                <div
                  key={rev.id}
                  className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-1.5"
                >
                  <div className="flex items-center justify-between">
                    <span className="font-bold text-sm">{rev.authorName}</span>
                    <span className="inline-flex items-center gap-0.5 text-xs font-bold text-amber-500">
                      <Star className="w-3.5 h-3.5 fill-amber-500" />
                      {rev.rating}.0
                    </span>
                  </div>
                  <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">{rev.comment}</p>
                </div>
              ))
            )}
          </div>
        </div>
      </section>
    </div>
  );
};
