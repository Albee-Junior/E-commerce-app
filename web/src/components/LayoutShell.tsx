import React from 'react';
import {
  Compass,
  Heart,
  Home,
  Mail,
  Moon,
  Package,
  ShieldCheck,
  ShoppingBag,
  Store,
  Sun,
  User as UserIcon,
  X
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { RouteId } from '../types';

export const LayoutShell: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const {
    route,
    navigate,
    settings,
    toggleTheme,
    setCurrency,
    cartCount,
    wishlistIds,
    unreadEmailCount,
    currentUser,
    toastMessage,
    clearToast
  } = useVerve();

  const isDark = settings.theme === 'dark';

  const navItems: { id: RouteId; label: string; icon: React.ReactNode; badge?: number }[] = [
    { id: 'home', label: 'Home', icon: <Home className="w-5 h-5" /> },
    { id: 'explore', label: 'Explore', icon: <Compass className="w-5 h-5" /> },
    { id: 'bag', label: 'Bag', icon: <ShoppingBag className="w-5 h-5" />, badge: cartCount },
    { id: 'orders', label: 'Orders', icon: <Package className="w-5 h-5" /> },
    { id: 'profile', label: 'Account', icon: <UserIcon className="w-5 h-5" /> }
  ];

  const isAuthScreen =
    route === 'login' ||
    route === 'signup' ||
    route === 'forgot-password' ||
    route === 'reset-password' ||
    route === 'otp-verify';

  return (
    <div className="min-h-screen flex flex-col bg-alabaster-bg text-alabaster-text dark:bg-obsidian-bg dark:text-obsidian-text">
      {/* Mobile-first Sticky Top Header */}
      <header className="sticky top-0 z-40 border-b border-alabaster-outline/80 dark:border-obsidian-outline/80 bg-alabaster-bg/85 dark:bg-obsidian-bg/85 backdrop-blur-xl">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={() => navigate('home')}
            className="flex items-center gap-2.5 group focus:outline-none"
          >
            <img
              src="/images/img_verve_launcher.jpg"
              alt="Verve"
              className="w-9 h-9 rounded-xl object-cover ring-1 ring-alabaster-outline dark:ring-obsidian-outline"
            />
            <div className="text-left">
              <span className="font-extrabold tracking-tight text-lg leading-none block">VERVE</span>
              <span className="text-[10px] font-mono uppercase tracking-widest text-alabaster-muted dark:text-obsidian-muted">
                Multi-Tenant Store
              </span>
            </div>
          </button>

          {/* Desktop Navigation */}
          <nav className="hidden md:flex items-center gap-1">
            {(['home', 'explore', 'bag', 'orders', 'merchant', 'legal'] as RouteId[]).map((tab) => {
              const active = route === tab;
              const label =
                tab === 'home'
                  ? 'Home'
                  : tab === 'explore'
                    ? 'Explore'
                    : tab === 'bag'
                      ? `Bag${cartCount > 0 ? ` (${cartCount})` : ''}`
                      : tab === 'orders'
                        ? 'Orders'
                        : tab === 'merchant'
                          ? 'Merchant'
                          : 'Privacy & Terms';
              return (
                <button
                  key={tab}
                  type="button"
                  onClick={() => navigate(tab)}
                  className={`px-3.5 py-2 rounded-xl text-sm font-semibold transition-colors ${
                    active
                      ? 'bg-alabaster-primary/12 text-alabaster-primary dark:bg-obsidian-primary/15 dark:text-obsidian-primary'
                      : 'text-alabaster-muted dark:text-obsidian-muted hover:text-alabaster-text dark:hover:text-obsidian-text hover:bg-alabaster-variant dark:hover:bg-obsidian-variant'
                  }`}
                >
                  {label}
                </button>
              );
            })}
            {currentUser?.role === 'ADMIN' && (
              <button
                type="button"
                onClick={() => navigate('admin')}
                className={`px-3.5 py-2 rounded-xl text-sm font-semibold flex items-center gap-1.5 transition-colors ${
                  route === 'admin'
                    ? 'bg-amber-500/15 text-amber-500'
                    : 'text-amber-600 dark:text-amber-400 hover:bg-amber-500/10'
                }`}
              >
                <ShieldCheck className="w-4 h-4" />
                Admin
              </button>
            )}
          </nav>

          {/* Right Quick Actions */}
          <div className="flex items-center gap-1.5 sm:gap-2">
            {currentUser && (
              <button
                type="button"
                onClick={() => navigate('profile')}
                className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-full text-xs font-mono font-semibold bg-amber-500/12 text-amber-600 dark:text-obsidian-tertiary border border-amber-500/25"
                title="Verve Loyalty Points"
              >
                {currentUser.loyaltyPoints} PTS
              </button>
            )}

            <select
              aria-label="Select currency"
              value={settings.currency}
              onChange={(e) => setCurrency(e.target.value as 'USD' | 'GHS' | 'EUR' | 'GBP')}
              className="min-h-[38px] px-2 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface text-xs font-mono font-bold focus:outline-none"
            >
              <option value="USD">USD ($)</option>
              <option value="GHS">GHS (₵)</option>
              <option value="EUR">EUR (€)</option>
              <option value="GBP">GBP (£)</option>
            </select>

            <button
              type="button"
              onClick={() => navigate('security-inbox')}
              aria-label="Security Inbox"
              className="relative min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl hover:bg-alabaster-variant dark:hover:bg-obsidian-variant transition-colors"
            >
              <Mail className="w-5 h-5" />
              {unreadEmailCount > 0 && (
                <span className="absolute top-1.5 right-1.5 w-4 h-4 rounded-full bg-amber-500 text-black text-[10px] font-bold flex items-center justify-center">
                  {unreadEmailCount}
                </span>
              )}
            </button>

            <button
              type="button"
              onClick={() => navigate('wishlist')}
              aria-label="Wishlist"
              className="relative min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl hover:bg-alabaster-variant dark:hover:bg-obsidian-variant transition-colors"
            >
              <Heart className="w-5 h-5" />
              {wishlistIds.length > 0 && (
                <span className="absolute top-1.5 right-1.5 w-4 h-4 rounded-full bg-rose-500 text-white text-[10px] font-bold flex items-center justify-center">
                  {wishlistIds.length}
                </span>
              )}
            </button>

            <button
              type="button"
              onClick={toggleTheme}
              aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
              className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl hover:bg-alabaster-variant dark:hover:bg-obsidian-variant transition-colors"
            >
              {isDark ? <Sun className="w-5 h-5 text-obsidian-tertiary" /> : <Moon className="w-5 h-5 text-alabaster-primary" />}
            </button>

            <button
              type="button"
              onClick={() => navigate('profile')}
              aria-label="Account"
              className="hidden md:inline-flex items-center gap-2 pl-2 pr-3 py-1.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface hover:border-alabaster-primary dark:hover:border-obsidian-primary transition-colors text-sm font-semibold"
            >
              <span className="w-7 h-7 rounded-lg bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold flex items-center justify-center">
                {currentUser
                  ? currentUser.fullName
                      .split(' ')
                      .map((p) => p[0])
                      .slice(0, 2)
                      .join('')
                  : 'G'}
              </span>
              <span className="max-w-[110px] truncate">
                {currentUser ? currentUser.fullName.split(' ')[0] : 'Sign In'}
              </span>
            </button>

            {currentUser?.role === 'MERCHANT' && (
              <button
                type="button"
                onClick={() => navigate('merchant')}
                aria-label="Merchant Storefront"
                className="md:hidden min-w-[44px] min-h-[44px] flex items-center justify-center rounded-xl bg-alabaster-primary/10 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary"
              >
                <Store className="w-5 h-5" />
              </button>
            )}
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className={`flex-1 w-full max-w-7xl mx-auto px-4 sm:px-6 py-5 sm:py-8 ${isAuthScreen ? '' : 'pb-24 md:pb-12'}`}>
        {children}
      </main>

      {/* Desktop Footer */}
      <footer className="hidden md:block border-t border-alabaster-outline dark:border-obsidian-outline py-6 text-xs text-alabaster-muted dark:text-obsidian-muted">
        <div className="max-w-7xl mx-auto px-6 flex items-center justify-between">
          <span>Verve Multi-Tenant Commerce • Stripe & Mobile Money Ready</span>
          <div className="flex items-center gap-4">
            <button type="button" onClick={() => navigate('legal', 'privacy')} className="hover:underline">
              Privacy Policy
            </button>
            <button type="button" onClick={() => navigate('legal', 'terms')} className="hover:underline">
              Terms of Service
            </button>
            <button type="button" onClick={() => navigate('settings')} className="hover:underline">
              Settings
            </button>
          </div>
        </div>
      </footer>

      {/* Mobile Bottom Navigation Bar */}
      {!isAuthScreen && (
        <nav
          aria-label="Mobile navigation"
          className="md:hidden fixed bottom-0 inset-x-0 z-40 border-t border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface/95 dark:bg-obsidian-surface/95 backdrop-blur-xl pb-safe"
        >
          <div className="grid grid-cols-5 h-16">
            {navItems.map((item) => {
              const active =
                route === item.id ||
                (item.id === 'bag' && route === 'checkout') ||
                (item.id === 'profile' && (route === 'settings' || route === 'legal' || route === 'merchant' || route === 'admin'));
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(item.id)}
                  className={`relative flex flex-col items-center justify-center gap-1 min-h-[48px] text-[11px] font-semibold transition-colors ${
                    active
                      ? 'text-alabaster-primary dark:text-obsidian-primary'
                      : 'text-alabaster-muted dark:text-obsidian-muted'
                  }`}
                >
                  <div className="relative">
                    {item.icon}
                    {item.badge !== undefined && item.badge > 0 && (
                      <span className="absolute -top-1.5 -right-2.5 min-w-[18px] h-[18px] px-1 rounded-full bg-alabaster-primary dark:bg-obsidian-primary text-white text-[10px] font-bold flex items-center justify-center">
                        {item.badge}
                      </span>
                    )}
                  </div>
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </nav>
      )}

      {/* Toast Notification */}
      {toastMessage && (
        <div className="fixed bottom-20 md:bottom-6 right-4 left-4 md:left-auto md:w-96 z-50 flex items-center justify-between gap-3 px-4 py-3 rounded-2xl shadow-editorial border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-text text-alabaster-bg dark:bg-obsidian-elevated dark:text-obsidian-text text-sm font-medium">
          <span>{toastMessage}</span>
          <button
            type="button"
            onClick={clearToast}
            aria-label="Dismiss notification"
            className="p-1 rounded-lg opacity-70 hover:opacity-100"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}
    </div>
  );
};
