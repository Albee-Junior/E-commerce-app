import React, { useState } from 'react';
import {
  ArrowLeft,
  Award,
  ChevronRight,
  CreditCard,
  Gavel,
  Heart,
  LogOut,
  Mail,
  MapPin,
  Moon,
  Package,
  Settings as SettingsIcon,
  ShieldCheck,
  Store,
  Sun,
  User as UserIcon
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { ProductCard } from '../components/ProductCard';
import { formatMoney } from '../data/seedData';
import { CurrencyCode } from '../types';

export const WishlistPage: React.FC = () => {
  const { products, wishlistIds, navigate } = useVerve();
  const saved = products.filter((p) => wishlistIds.includes(p.id));

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl sm:text-3xl font-extrabold">Saved Items ({saved.length})</h1>
        <button
          type="button"
          onClick={() => navigate('explore')}
          className="text-sm font-semibold text-alabaster-primary dark:text-obsidian-primary hover:underline"
        >
          Browse Drops
        </button>
      </div>

      {saved.length === 0 ? (
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline p-12 text-center space-y-3">
          <Heart className="w-10 h-10 mx-auto text-alabaster-muted dark:text-obsidian-muted" />
          <p className="font-bold">Nothing saved yet</p>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Tap the heart icon on any product to bookmark it for later.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3.5 sm:gap-5">
          {saved.map((p) => (
            <ProductCard key={p.id} product={p} />
          ))}
        </div>
      )}
    </div>
  );
};

export const ProfilePage: React.FC = () => {
  const {
    currentUser,
    orders,
    wishlistIds,
    unreadEmailCount,
    settings,
    toggleTheme,
    navigate,
    updateAddress,
    signOut
  } = useVerve();

  const [editingAddress, setEditingAddress] = useState(false);
  const [street, setStreet] = useState(currentUser?.savedAddress ?? '');
  const [cityZip, setCityZip] = useState(currentUser?.savedCityZip ?? '');
  const [phone, setPhone] = useState(currentUser?.phone ?? '');

  if (!currentUser) {
    return (
      <div className="max-w-md mx-auto py-12 text-center space-y-4">
        <div className="w-16 h-16 rounded-2xl mx-auto flex items-center justify-center bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
          <UserIcon className="w-8 h-8" />
        </div>
        <h1 className="text-2xl font-extrabold">Sign in to Verve</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Access saved Stripe cards, loyalty rewards, Google ownership security, and real-time order tracking.
        </p>
        <div className="space-y-2.5 pt-2">
          <button
            type="button"
            onClick={() => navigate('login')}
            className="w-full min-h-[50px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
          >
            Sign In
          </button>
          <button
            type="button"
            onClick={() => navigate('signup')}
            className="w-full min-h-[50px] rounded-2xl border border-alabaster-outline dark:border-obsidian-outline font-bold"
          >
            Create Account
          </button>
          <button
            type="button"
            onClick={() => navigate('legal')}
            className="text-xs font-semibold text-alabaster-primary dark:text-obsidian-primary hover:underline pt-2"
          >
            Privacy Policy &amp; Terms
          </button>
        </div>
      </div>
    );
  }

  const initials = currentUser.fullName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('');

  return (
    <div className="max-w-3xl mx-auto space-y-5">
      {/* Header Card */}
      <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 flex items-center gap-4">
        <div className="w-16 h-16 rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xl font-extrabold flex items-center justify-center shrink-0">
          {initials}
        </div>
        <div className="min-w-0 flex-1">
          <h1 className="text-xl font-extrabold truncate">{currentUser.fullName}</h1>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted truncate">{currentUser.email}</p>
          <div className="flex flex-wrap gap-2 mt-2">
            <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-amber-500/15 text-amber-500">
              {currentUser.tier}
            </span>
            <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-alabaster-primary/15 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
              {currentUser.role}
            </span>
            <span
              className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold ${
                currentUser.accountLocked
                  ? 'bg-rose-500/15 text-rose-500'
                  : currentUser.ownershipVerified
                    ? 'bg-emerald-500/15 text-emerald-500'
                    : 'bg-amber-500/15 text-amber-500'
              }`}
            >
              {currentUser.accountLocked
                ? 'FRAUD LOCKED'
                : currentUser.ownershipVerified
                  ? 'OWNER VERIFIED'
                  : 'OTP REQUIRED'}
            </span>
          </div>
        </div>
      </div>

      {/* Stats */}
      <div className="grid grid-cols-2 gap-3.5">
        <button
          type="button"
          onClick={() => navigate('orders')}
          className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 text-left hover:border-alabaster-primary"
        >
          <span className="text-2xl font-extrabold block">{orders.length}</span>
          <span className="text-xs text-alabaster-muted dark:text-obsidian-muted font-semibold">Orders</span>
        </button>
        <button
          type="button"
          onClick={() => navigate('wishlist')}
          className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 text-left hover:border-alabaster-primary"
        >
          <span className="text-2xl font-extrabold block">{wishlistIds.length}</span>
          <span className="text-xs text-alabaster-muted dark:text-obsidian-muted font-semibold">Saved Items</span>
        </button>
      </div>

      {/* Loyalty Points Card */}
      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Award className="w-6 h-6 text-amber-500 shrink-0" />
          <div>
            <p className="font-bold text-sm">Verve Loyalty Points</p>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              {currentUser.loyaltyPoints >= 500
                ? `Use code LOYAL10 in Bag for ${formatMoney(10, settings.currency)} off`
                : `Earn 10 pts per $1 spent (${500 - currentUser.loyaltyPoints} pts to ${formatMoney(10, settings.currency)} reward)`}
            </p>
          </div>
        </div>
        <span className="px-3 py-1 rounded-full text-xs font-mono font-bold bg-amber-500/15 text-amber-500 shrink-0">
          {currentUser.loyaltyPoints} PTS
        </span>
      </div>

      {/* Dark/Light Toggle */}
      <button
        type="button"
        onClick={toggleTheme}
        className="w-full rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center justify-between"
      >
        <div className="flex items-center gap-3">
          {settings.theme === 'dark' ? (
            <Moon className="w-5 h-5 text-obsidian-primary" />
          ) : (
            <Sun className="w-5 h-5 text-amber-500" />
          )}
          <div className="text-left">
            <p className="font-bold text-sm">Appearance Theme</p>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              {settings.theme === 'dark' ? 'Obsidian Luxury Dark' : 'Editorial Alabaster Light'}
            </p>
          </div>
        </div>
        <span className="text-xs font-bold text-alabaster-primary dark:text-obsidian-primary">Switch</span>
      </button>

      {/* Shipping & Vault Card */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-2">
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-1.5 text-sm font-bold">
              <MapPin className="w-4 h-4 text-alabaster-primary dark:text-obsidian-primary" />
              Shipping Address
            </span>
            <button
              type="button"
              onClick={() => {
                setStreet(currentUser.savedAddress);
                setCityZip(currentUser.savedCityZip);
                setPhone(currentUser.phone);
                setEditingAddress((v) => !v);
              }}
              className="text-xs font-bold text-alabaster-primary dark:text-obsidian-primary"
            >
              {editingAddress ? 'Cancel' : 'Edit'}
            </button>
          </div>
          {editingAddress ? (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                updateAddress(street, cityZip, phone);
                setEditingAddress(false);
              }}
              className="space-y-2 pt-1"
            >
              <input
                value={street}
                onChange={(e) => setStreet(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs"
              />
              <input
                value={cityZip}
                onChange={(e) => setCityZip(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs"
              />
              <input
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs"
              />
              <button
                type="submit"
                className="w-full py-2 rounded-lg bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold"
              >
                Save Address
              </button>
            </form>
          ) : (
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted leading-relaxed">
              {currentUser.savedAddress}
              <br />
              {currentUser.savedCityZip}
              <br />
              {currentUser.phone}
            </p>
          )}
        </div>

        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex flex-col justify-between">
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-1.5 text-sm font-bold">
              <CreditCard className="w-4 h-4 text-emerald-500" />
              Stripe Vault Card
            </span>
            <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-500/15 text-emerald-500">
              DEFAULT
            </span>
          </div>
          <p className="font-mono text-sm font-semibold pt-2">
            {currentUser.defaultCardBrand} •••• {currentUser.defaultCardLast4}
          </p>
        </div>
      </div>

      {/* Navigation Links */}
      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface divide-y divide-alabaster-outline dark:divide-obsidian-outline overflow-hidden">
        <ProfileRow
          icon={<Mail className="w-4 h-4 text-amber-500" />}
          label={`Security Inbox & Fraud Shield${unreadEmailCount > 0 ? ` (${unreadEmailCount} unread)` : ''}`}
          onClick={() => navigate('security-inbox')}
        />
        <ProfileRow
          icon={<Store className="w-4 h-4" />}
          label={currentUser.tenantId ? 'Merchant Store & Storage' : 'Launch a Merchant Store'}
          onClick={() => navigate('merchant')}
        />
        {currentUser.role === 'ADMIN' && (
          <ProfileRow
            icon={<ShieldCheck className="w-4 h-4 text-amber-500" />}
            label="Platform Admin Console"
            onClick={() => navigate('admin')}
          />
        )}
        <ProfileRow
          icon={<Package className="w-4 h-4" />}
          label="Order Tracking Dashboard"
          onClick={() => navigate('orders')}
        />
        <ProfileRow
          icon={<Gavel className="w-4 h-4" />}
          label={`Privacy Policy & Terms (v${currentUser.acceptedTermsVersion})`}
          onClick={() => navigate('legal')}
        />
        <ProfileRow
          icon={<SettingsIcon className="w-4 h-4" />}
          label="Settings, Currency & Push Alerts"
          onClick={() => navigate('settings')}
        />
        <ProfileRow icon={<LogOut className="w-4 h-4 text-rose-500" />} label="Sign Out" onClick={signOut} />
      </div>
    </div>
  );
};

const ProfileRow: React.FC<{ icon: React.ReactNode; label: string; onClick: () => void }> = ({
  icon,
  label,
  onClick
}) => (
  <button
    type="button"
    onClick={onClick}
    className="w-full min-h-[54px] px-4 flex items-center justify-between text-sm font-semibold hover:bg-alabaster-variant/50 dark:hover:bg-obsidian-variant/50 transition-colors"
  >
    <span className="flex items-center gap-3">
      {icon}
      <span>{label}</span>
    </span>
    <ChevronRight className="w-4 h-4 text-alabaster-muted dark:text-obsidian-muted" />
  </button>
);

export const SettingsPage: React.FC = () => {
  const { settings, toggleTheme, setCurrency, updateSetting, navigate, goBack } = useVerve();

  return (
    <div className="max-w-2xl mx-auto space-y-6">
      <button
        type="button"
        onClick={goBack}
        className="min-h-[44px] inline-flex items-center gap-2 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted"
      >
        <ArrowLeft className="w-4 h-4" />
        Back
      </button>

      <h1 className="text-2xl sm:text-3xl font-extrabold">Settings</h1>

      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
        <h2 className="font-bold text-base">Appearance &amp; Currency</h2>
        <div className="flex items-center justify-between">
          <div>
            <p className="text-sm font-semibold">Theme Mode</p>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              Current: {settings.theme === 'dark' ? 'Obsidian Dark' : 'Editorial Light'}
            </p>
          </div>
          <button
            type="button"
            onClick={toggleTheme}
            className="min-h-[40px] px-4 rounded-xl bg-alabaster-variant dark:bg-obsidian-variant text-xs font-bold"
          >
            Toggle {settings.theme === 'dark' ? 'Light' : 'Dark'}
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-sm font-semibold">Display Currency</span>
          <div className="flex flex-wrap gap-1.5">
            {(['USD', 'GHS', 'EUR', 'GBP'] as CurrencyCode[]).map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setCurrency(c)}
                className={`min-h-[36px] px-3 rounded-lg text-xs font-mono font-bold border ${
                  settings.currency === c
                    ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white border-transparent'
                    : 'border-alabaster-outline dark:border-obsidian-outline'
                }`}
              >
                {c === 'GHS' ? 'GHS (₵)' : c}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
        <h2 className="font-bold text-base">Notifications, Privacy &amp; Legal</h2>
        <label className="flex items-center justify-between cursor-pointer">
          <span className="text-sm font-semibold">Live Shipment Alerts</span>
          <input
            type="checkbox"
            checked={settings.pushShipmentsEnabled}
            onChange={(e) => updateSetting('pushShipmentsEnabled', e.target.checked)}
            className="w-5 h-5 accent-obsidian-primary"
          />
        </label>
        <label className="flex items-center justify-between cursor-pointer">
          <span className="text-sm font-semibold">Personalized Recommendations</span>
          <input
            type="checkbox"
            checked={settings.personalizedRecommendationsEnabled}
            onChange={(e) => updateSetting('personalizedRecommendationsEnabled', e.target.checked)}
            className="w-5 h-5 accent-obsidian-primary"
          />
        </label>
        <button
          type="button"
          onClick={() => navigate('legal')}
          className="w-full min-h-[46px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline flex items-center justify-between text-sm font-semibold"
        >
          <span>Privacy Policy &amp; Terms Center</span>
          <ChevronRight className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
};
