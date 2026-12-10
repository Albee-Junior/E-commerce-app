import React, { useMemo } from 'react';
import { Search, SlidersHorizontal, Store, X } from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { CatalogSort, PriceRangeFilter } from '../types';
import { ProductCard } from '../components/ProductCard';

const CATEGORIES = ['All', 'Audio', 'Wearables', 'Footwear', 'Apparel', 'Home Tech', 'Accessories'];

const PRICE_RANGES: { id: PriceRangeFilter; label: string }[] = [
  { id: 'ALL', label: 'Any Price' },
  { id: 'UNDER_150', label: 'Under $150' },
  { id: 'MID_150_350', label: '$150–$350' },
  { id: 'LUXURY_350_PLUS', label: '$350+' }
];

export const ExplorePage: React.FC = () => {
  const {
    products,
    tenants,
    searchQuery,
    setSearchQuery,
    selectedCategory,
    setSelectedCategory,
    selectedTenantFilter,
    setSelectedTenantFilter,
    selectedPriceRange,
    setSelectedPriceRange,
    sortOption,
    setSortOption
  } = useVerve();

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return products
      .filter((p) => {
        if (selectedCategory !== 'All' && p.category !== selectedCategory) return false;
        if (selectedTenantFilter !== 'ALL' && p.tenantId !== selectedTenantFilter) return false;
        if (selectedPriceRange === 'UNDER_150' && p.price >= 150) return false;
        if (selectedPriceRange === 'MID_150_350' && (p.price < 150 || p.price > 350)) return false;
        if (selectedPriceRange === 'LUXURY_350_PLUS' && p.price <= 350) return false;
        if (!q) return true;
        return (
          p.name.toLowerCase().includes(q) ||
          p.brand.toLowerCase().includes(q) ||
          p.category.toLowerCase().includes(q) ||
          p.tags.some((t) => t.toLowerCase().includes(q))
        );
      })
      .sort((a, b) => {
        switch (sortOption) {
          case 'PRICE_ASC':
            return a.price - b.price;
          case 'PRICE_DESC':
            return b.price - a.price;
          case 'TOP_RATED':
            return b.rating - a.rating;
          default:
            return Number(b.isFeatured) - Number(a.isFeatured);
        }
      });
  }, [products, searchQuery, selectedCategory, selectedTenantFilter, selectedPriceRange, sortOption]);

  return (
    <div className="space-y-5 sm:space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">Categories &amp; Collections</h1>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Filter across multi-tenant storefronts, categories, and price tiers.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <SlidersHorizontal className="w-4 h-4 text-alabaster-muted dark:text-obsidian-muted" />
          <select
            value={sortOption}
            onChange={(e) => setSortOption(e.target.value as CatalogSort)}
            aria-label="Sort catalog"
            className="min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface text-sm font-semibold focus:outline-none focus:border-alabaster-primary dark:focus:border-obsidian-primary"
          >
            <option value="RECOMMENDED">Recommended</option>
            <option value="PRICE_ASC">Price: Low to High</option>
            <option value="PRICE_DESC">Price: High to Low</option>
            <option value="TOP_RATED">Top Rated</option>
          </select>
        </div>
      </div>

      {/* Search Bar */}
      <div className="relative">
        <Search className="w-5 h-5 absolute left-4 top-1/2 -translate-y-1/2 text-alabaster-muted dark:text-obsidian-muted" />
        <input
          type="search"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search headphones, titanium watches, merino, Studio Kuro..."
          className="w-full min-h-[50px] pl-11 pr-11 rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface text-sm focus:outline-none focus:border-alabaster-primary dark:focus:border-obsidian-primary"
        />
        {searchQuery && (
          <button
            type="button"
            onClick={() => setSearchQuery('')}
            aria-label="Clear search"
            className="absolute right-3 top-1/2 -translate-y-1/2 p-1.5 rounded-lg hover:bg-alabaster-variant dark:hover:bg-obsidian-variant"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Category Chips */}
      <div className="flex gap-2 overflow-x-auto no-scrollbar pb-1">
        {CATEGORIES.map((cat) => {
          const active = selectedCategory === cat;
          return (
            <button
              key={cat}
              type="button"
              onClick={() => setSelectedCategory(cat)}
              className={`shrink-0 min-h-[40px] px-4 rounded-xl text-xs sm:text-sm font-semibold border transition-colors ${
                active
                  ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white border-transparent'
                  : 'bg-alabaster-surface dark:bg-obsidian-surface border-alabaster-outline dark:border-obsidian-outline'
              }`}
            >
              {cat}
            </button>
          );
        })}
      </div>

      {/* Storefront & Price Filter Strips */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        <div className="flex items-center gap-2 overflow-x-auto no-scrollbar">
          <Store className="w-4 h-4 shrink-0 text-alabaster-muted dark:text-obsidian-muted" />
          <button
            type="button"
            onClick={() => setSelectedTenantFilter('ALL')}
            className={`shrink-0 min-h-[36px] px-3 rounded-lg text-xs font-semibold border ${
              selectedTenantFilter === 'ALL'
                ? 'bg-emerald-500/15 text-emerald-500 border-emerald-500/40'
                : 'border-alabaster-outline dark:border-obsidian-outline'
            }`}
          >
            All Stores
          </button>
          {tenants
            .filter((t) => t.status === 'ACTIVE')
            .map((tenant) => (
              <button
                key={tenant.id}
                type="button"
                onClick={() => setSelectedTenantFilter(tenant.id)}
                className={`shrink-0 min-h-[36px] px-3 rounded-lg text-xs font-semibold border ${
                  selectedTenantFilter === tenant.id
                    ? 'bg-emerald-500/15 text-emerald-500 border-emerald-500/40'
                    : 'border-alabaster-outline dark:border-obsidian-outline'
                }`}
              >
                {tenant.storeName}
              </button>
            ))}
        </div>

        <div className="flex items-center gap-2 overflow-x-auto no-scrollbar md:justify-end">
          {PRICE_RANGES.map((range) => (
            <button
              key={range.id}
              type="button"
              onClick={() => setSelectedPriceRange(range.id)}
              className={`shrink-0 min-h-[36px] px-3 rounded-lg text-xs font-semibold border ${
                selectedPriceRange === range.id
                  ? 'bg-amber-500/15 text-amber-500 border-amber-500/40'
                  : 'border-alabaster-outline dark:border-obsidian-outline'
              }`}
            >
              {range.label}
            </button>
          ))}
        </div>
      </div>

      {/* Results */}
      <div className="flex items-center justify-between text-xs font-mono text-alabaster-muted dark:text-obsidian-muted">
        <span>{filtered.length} ITEMS MATCHING</span>
        {(selectedCategory !== 'All' || selectedTenantFilter !== 'ALL' || selectedPriceRange !== 'ALL' || searchQuery) && (
          <button
            type="button"
            onClick={() => {
              setSearchQuery('');
              setSelectedCategory('All');
              setSelectedTenantFilter('ALL');
              setSelectedPriceRange('ALL');
            }}
            className="text-alabaster-primary dark:text-obsidian-primary font-semibold hover:underline"
          >
            Reset Filters
          </button>
        )}
      </div>

      {filtered.length === 0 ? (
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline p-10 text-center space-y-2">
          <p className="font-bold text-lg">No matching products</p>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Try clearing a storefront or price filter to browse more drops.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3.5 sm:gap-5">
          {filtered.map((prod) => (
            <ProductCard key={prod.id} product={prod} />
          ))}
        </div>
      )}
    </div>
  );
};
