import React from 'react';
import { ArrowRight, Sparkles, Truck } from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { ProductCard } from '../components/ProductCard';

const CATEGORIES = ['All', 'Audio', 'Wearables', 'Footwear', 'Apparel', 'Home Tech', 'Accessories'];

export const HomePage: React.FC = () => {
  const {
    products,
    recommendations,
    recentlyViewedProducts,
    navigate,
    setSelectedCategory,
    currentUser,
    settings
  } = useVerve();

  const jumpToCategory = (category: string) => {
    setSelectedCategory(category);
    navigate('explore');
  };

  return (
    <div className="space-y-8 sm:space-y-10">
      {/* Mobile-First Editorial Hero Banner */}
      <section className="relative rounded-3xl overflow-hidden border border-alabaster-outline dark:border-obsidian-outline min-h-[280px] sm:min-h-[360px] flex items-end">
        <img
          src="/images/img_hero_editorial.jpg"
          alt="Verve Luxury Tech Collection"
          className="absolute inset-0 w-full h-full object-cover"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-obsidian-bg via-obsidian-bg/70 to-obsidian-bg/20" />
        <div className="relative z-10 p-6 sm:p-10 max-w-2xl space-y-3 text-white">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/15 backdrop-blur-md text-xs font-semibold tracking-wide">
            <Sparkles className="w-3.5 h-3.5 text-obsidian-secondary" />
            <span>
              {currentUser ? `Welcome back, ${currentUser.fullName.split(' ')[0]}` : 'Winter 2026 Multi-Tenant Drop'}
            </span>
          </div>
          <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight leading-tight">
            Engineered Objects. Curated Stores.
          </h1>
          <p className="text-sm sm:text-base text-slate-200 leading-relaxed">
            Shop independent luxury tech & technical apparel labels with instant Stripe or Mobile Money checkout and live shipment telemetry.
          </p>
          <div className="pt-2 flex flex-wrap gap-3">
            <button
              type="button"
              onClick={() => navigate('explore')}
              className="min-h-[48px] px-5 py-3 rounded-2xl bg-obsidian-primary hover:bg-blue-500 text-white text-sm font-bold inline-flex items-center gap-2 shadow-glow transition-all"
            >
              Explore Drops
              <ArrowRight className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={() => navigate('orders')}
              className="min-h-[48px] px-5 py-3 rounded-2xl bg-white/15 hover:bg-white/25 backdrop-blur-md text-white text-sm font-semibold inline-flex items-center gap-2 transition-all"
            >
              <Truck className="w-4 h-4" />
              Track Orders
            </button>
          </div>
        </div>
      </section>

      {/* Quick Category Pills */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg sm:text-xl font-bold">Browse Collections</h2>
          <button
            type="button"
            onClick={() => navigate('explore')}
            className="text-xs sm:text-sm font-semibold text-alabaster-primary dark:text-obsidian-primary hover:underline"
          >
            View all
          </button>
        </div>
        <div className="flex gap-2.5 overflow-x-auto no-scrollbar pb-1">
          {CATEGORIES.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => jumpToCategory(cat)}
              className="shrink-0 min-h-[44px] px-4 rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface hover:border-alabaster-primary dark:hover:border-obsidian-primary text-sm font-semibold transition-colors"
            >
              {cat}
            </button>
          ))}
        </div>
      </section>

      {/* Personalized Recommendations */}
      <section className="space-y-4">
        <div className="flex items-end justify-between gap-2">
          <div>
            <span className="text-[11px] font-mono uppercase tracking-widest text-alabaster-secondary dark:text-obsidian-secondary font-semibold">
              {settings.personalizedRecommendationsEnabled ? 'Personalized Affinity Engine' : 'Editorial Spotlight'}
            </span>
            <h2 className="text-xl sm:text-2xl font-extrabold">Matched For You</h2>
          </div>
          <button
            type="button"
            onClick={() => navigate('legal', 'privacy')}
            className="text-xs text-alabaster-muted dark:text-obsidian-muted hover:underline"
          >
            Personalization Settings
          </button>
        </div>

        <div className="grid grid-cols-2 lg:grid-cols-3 gap-3.5 sm:gap-5">
          {recommendations.slice(0, 6).map((rec) => (
            <ProductCard
              key={rec.product.id}
              product={rec.product}
              matchScore={rec.matchScore}
              reason={rec.reason}
            />
          ))}
        </div>
      </section>

      {/* Recently Viewed Carousel */}
      {recentlyViewedProducts.length > 0 && (
        <section className="space-y-4">
          <h2 className="text-xl sm:text-2xl font-extrabold">Recently Viewed</h2>
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3.5 sm:gap-5">
            {recentlyViewedProducts.slice(0, 4).map((prod) => (
              <ProductCard key={prod.id} product={prod} />
            ))}
          </div>
        </section>
      )}

      {/* New & Essential */}
      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-xl sm:text-2xl font-extrabold">New &amp; Essential</h2>
          <span className="text-xs font-mono text-alabaster-muted dark:text-obsidian-muted">
            {products.length} SKUs LIVE
          </span>
        </div>
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3.5 sm:gap-5">
          {products.slice(0, 8).map((prod) => (
            <ProductCard key={prod.id} product={prod} />
          ))}
        </div>
      </section>
    </div>
  );
};
