import React, { useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  PackagePlus,
  Plus,
  ShieldAlert,
  ShieldCheck,
  Store,
  Zap
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { formatMoney, STORAGE_PLANS } from '../data/seedData';
import { PaymentMethodType, SubscriptionTier } from '../types';

export const MerchantDashboardPage: React.FC = () => {
  const {
    currentUser,
    currentTenant,
    products,
    orders,
    launchMerchantStore,
    addMerchantProduct,
    restockProduct,
    subscribeStoragePlan,
    navigate,
    settings
  } = useVerve();

  const [storeNameInput, setStoreNameInput] = useState('');
  const [skuName, setSkuName] = useState('');
  const [skuCategory, setSkuCategory] = useState('Home Tech');
  const [skuPrice, setSkuPrice] = useState('149');
  const [skuStock, setSkuStock] = useState('8');
  const [skuDesc, setSkuDesc] = useState('');
  const [upgradeMethod, setUpgradeMethod] = useState<PaymentMethodType>('MOBILE_MONEY');
  const [momoPhone, setMomoPhone] = useState('024 882 9910');
  const [momoPin, setMomoPin] = useState('2468');
  const [error, setError] = useState<string | null>(null);

  if (!currentUser) {
    return (
      <div className="max-w-md mx-auto py-14 text-center space-y-4">
        <Store className="w-12 h-12 mx-auto text-alabaster-primary dark:text-obsidian-primary" />
        <h1 className="text-2xl font-extrabold">Merchant Storefront Workspace</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Sign in or register as a merchant to launch your multi-tenant store.
        </p>
        <button
          type="button"
          onClick={() => navigate('login')}
          className="min-h-[48px] px-6 rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Sign In
        </button>
      </div>
    );
  }

  if (!currentTenant) {
    return (
      <div className="max-w-lg mx-auto py-8 space-y-5">
        <h1 className="text-2xl sm:text-3xl font-extrabold">Launch Your Multi-Tenant Store</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Every registered merchant receives a Starter Storefront with 5 SKU slots, 50 unit capacity, and 1 starter drop.
        </p>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            const res = launchMerchantStore(storeNameInput);
            if (!res.ok) setError(res.error ?? 'Could not launch store');
          }}
          className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4"
        >
          <input
            type="text"
            required
            value={storeNameInput}
            onChange={(e) => setStoreNameInput(e.target.value)}
            placeholder="Storefront Name (e.g. Atelier Kai)"
            className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
          {error && <p className="text-xs font-semibold text-rose-500">{error}</p>}
          <button
            type="submit"
            className="w-full min-h-[50px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
          >
            Provision Starter Storefront
          </button>
        </form>
      </div>
    );
  }

  const tenantProducts = products.filter((p) => p.tenantId === currentTenant.id);
  const tenantOrders = orders.filter((o) => o.tenantId === currentTenant.id);
  const usedUnits = tenantProducts.reduce((sum, p) => sum + p.stockCount, 0);
  const skuRatio = Math.min(100, Math.round((tenantProducts.length / currentTenant.maxSkuSlots) * 100));
  const unitRatio = Math.min(100, Math.round((usedUnits / currentTenant.maxUnitCapacity) * 100));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <span className="text-xs font-mono uppercase tracking-widest text-alabaster-muted dark:text-obsidian-muted">
            Tenant ID: {currentTenant.slug}
          </span>
          <h1 className="text-2xl sm:text-3xl font-extrabold">{currentTenant.storeName}</h1>
        </div>
        <div className="flex items-center gap-2">
          <span className="px-3 py-1 rounded-full text-xs font-bold bg-alabaster-primary/15 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
            {currentTenant.subscriptionTier} TIER
          </span>
          <span
            className={`px-3 py-1 rounded-full text-xs font-bold ${
              currentTenant.status === 'ACTIVE'
                ? 'bg-emerald-500/15 text-emerald-500'
                : 'bg-rose-500/15 text-rose-500'
            }`}
          >
            {currentTenant.status}
          </span>
        </div>
      </div>

      {/* Storage Quota Gauges */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-2">
          <div className="flex justify-between text-xs font-bold">
            <span>SKU Slots Used</span>
            <span className="font-mono">
              {tenantProducts.length} / {currentTenant.maxSkuSlots}
            </span>
          </div>
          <div className="h-2.5 rounded-full bg-alabaster-variant dark:bg-obsidian-variant overflow-hidden">
            <div className="h-full bg-alabaster-primary dark:bg-obsidian-primary" style={{ width: `${skuRatio}%` }} />
          </div>
        </div>
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-2">
          <div className="flex justify-between text-xs font-bold">
            <span>Inventory Units Capacity</span>
            <span className="font-mono">
              {usedUnits} / {currentTenant.maxUnitCapacity}
            </span>
          </div>
          <div className="h-2.5 rounded-full bg-alabaster-variant dark:bg-obsidian-variant overflow-hidden">
            <div className="h-full bg-emerald-500" style={{ width: `${unitRatio}%` }} />
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Add Inventory Form */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            const res = addMerchantProduct({
              tenantId: currentTenant.id,
              name: skuName,
              category: skuCategory,
              price: Number(skuPrice) || 99,
              stockCount: Number(skuStock) || 5,
              description: skuDesc
            });
            if (!res.ok) setError(res.error ?? 'Failed to add product');
            else {
              setSkuName('');
              setSkuDesc('');
            }
          }}
          className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-3 h-fit"
        >
          <div className="flex items-center gap-2">
            <PackagePlus className="w-5 h-5 text-alabaster-primary dark:text-obsidian-primary" />
            <h2 className="font-bold text-base">Add Inventory SKU</h2>
          </div>
          <input
            type="text"
            required
            value={skuName}
            onChange={(e) => setSkuName(e.target.value)}
            placeholder="Product Name"
            className="w-full min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
          <select
            value={skuCategory}
            onChange={(e) => setSkuCategory(e.target.value)}
            className="w-full min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface text-sm"
          >
            {['Home Tech', 'Audio', 'Wearables', 'Footwear', 'Apparel', 'Accessories'].map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
          <div className="grid grid-cols-2 gap-2.5">
            <input
              type="number"
              min={1}
              value={skuPrice}
              onChange={(e) => setSkuPrice(e.target.value)}
              placeholder="Price ($)"
              className="min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
            />
            <input
              type="number"
              min={1}
              value={skuStock}
              onChange={(e) => setSkuStock(e.target.value)}
              placeholder="Units"
              className="min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
            />
          </div>
          <textarea
            rows={2}
            value={skuDesc}
            onChange={(e) => setSkuDesc(e.target.value)}
            placeholder="Short description..."
            className="w-full p-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
          {error && <p className="text-xs font-semibold text-rose-500">{error}</p>}
          <button
            type="submit"
            className="w-full min-h-[46px] rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-sm font-bold"
          >
            Publish SKU
          </button>
        </form>

        {/* Inventory List */}
        <div className="lg:col-span-2 space-y-3">
          <h2 className="font-bold text-lg">Storefront Inventory ({tenantProducts.length} SKUs)</h2>
          {tenantProducts.map((prod) => (
            <div
              key={prod.id}
              className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center justify-between gap-3"
            >
              <div>
                <p className="font-bold text-sm">{prod.name}</p>
                <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
                  {prod.category} • {formatMoney(prod.price, settings.currency)} • {prod.stockCount} units
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  const res = restockProduct(currentTenant.id, prod.id, 5);
                  if (!res.ok && res.error) setError(res.error);
                }}
                className="min-h-[38px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold inline-flex items-center gap-1"
              >
                <Plus className="w-3.5 h-3.5" />
                +5 Stock
              </button>
            </div>
          ))}

          <p className="text-xs font-mono text-alabaster-muted dark:text-obsidian-muted pt-2">
            STORE ORDERS RECORDED: {tenantOrders.length}
          </p>
        </div>
      </div>

      {/* Storage Tier Subscriptions */}
      <section className="space-y-4 pt-4 border-t border-alabaster-outline dark:border-obsidian-outline">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-xl font-extrabold flex items-center gap-2">
              <Zap className="w-5 h-5 text-amber-500" />
              Upgrade Inventory Storage
            </h2>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              Pay instantly via Stripe Card or Mobile Money to unlock more SKU slots &amp; warehouse units.
            </p>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setUpgradeMethod('MOBILE_MONEY')}
              className={`px-3 py-1.5 rounded-lg text-xs font-bold border ${
                upgradeMethod === 'MOBILE_MONEY'
                  ? 'border-amber-500 bg-amber-500/15 text-amber-500'
                  : 'border-alabaster-outline dark:border-obsidian-outline'
              }`}
            >
              Mobile Money
            </button>
            <button
              type="button"
              onClick={() => setUpgradeMethod('STRIPE_CARD')}
              className={`px-3 py-1.5 rounded-lg text-xs font-bold border ${
                upgradeMethod === 'STRIPE_CARD'
                  ? 'border-alabaster-primary bg-alabaster-primary/15 text-alabaster-primary'
                  : 'border-alabaster-outline dark:border-obsidian-outline'
              }`}
            >
              Stripe Card
            </button>
          </div>
        </div>

        {upgradeMethod === 'MOBILE_MONEY' && (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 max-w-md">
            <input
              value={momoPhone}
              onChange={(e) => setMomoPhone(e.target.value)}
              placeholder="MoMo Phone"
              className="min-h-[42px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs font-mono"
            />
            <input
              type="password"
              value={momoPin}
              onChange={(e) => setMomoPin(e.target.value)}
              placeholder="4-digit PIN"
              className="min-h-[42px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs font-mono"
            />
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          {STORAGE_PLANS.map((plan) => {
            const isCurrent = currentTenant.subscriptionTier === plan.tierCode;
            return (
              <div
                key={plan.tierCode}
                className={`rounded-2xl border p-5 space-y-3 ${
                  isCurrent
                    ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/5 dark:bg-obsidian-primary/10'
                    : 'border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface'
                }`}
              >
                <div className="flex justify-between items-center">
                  <span className="font-extrabold">{plan.title}</span>
                  <span className="font-mono font-bold text-sm">
                    {plan.monthlyFeeUsd === 0 ? 'Free' : `${formatMoney(plan.monthlyFeeUsd, settings.currency)}/mo`}
                  </span>
                </div>
                <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">{plan.description}</p>
                <p className="text-xs font-mono font-bold">
                  {plan.maxSkus} SKUs • {plan.maxUnits} Units
                </p>
                <button
                  type="button"
                  disabled={isCurrent}
                  onClick={() => {
                    const res = subscribeStoragePlan({
                      tenantId: currentTenant.id,
                      plan: plan.tierCode as SubscriptionTier,
                      paymentMethod: upgradeMethod,
                      momoPhone,
                      momoPin
                    });
                    if (!res.ok && res.error) setError(res.error);
                  }}
                  className="w-full min-h-[42px] rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold disabled:opacity-40"
                >
                  {isCurrent ? 'Active Plan' : `Upgrade to ${plan.title}`}
                </button>
              </div>
            );
          })}
        </div>
      </section>
    </div>
  );
};

export const AdminDashboardPage: React.FC = () => {
  const {
    currentUser,
    users,
    orders,
    tenants,
    auditLogs,
    securityEvents,
    approveTransaction,
    refundTransaction,
    setTenantStatus,
    adminUnlockAccount,
    goBack,
    settings
  } = useVerve();

  const lockedUsers = users.filter((u) => u.accountLocked || (u.lockedUntil && u.lockedUntil > Date.now()));

  const [refundTarget, setRefundTarget] = useState<string | null>(null);
  const [refundReason, setRefundReason] = useState('Customer requested cancellation');

  if (currentUser?.role !== 'ADMIN') {
    return (
      <div className="max-w-md mx-auto py-16 text-center space-y-3">
        <ShieldAlert className="w-12 h-12 mx-auto text-rose-500" />
        <h1 className="text-2xl font-extrabold">403 — Admin Access Restricted</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Sign in with Platform Admin credentials (admin@verve.shop) to review settlements, issue refunds, and govern stores.
        </p>
        <button
          type="button"
          onClick={goBack}
          className="min-h-[44px] px-5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-sm font-bold inline-flex items-center gap-1.5"
        >
          <ArrowLeft className="w-4 h-4" />
          Go Back
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div className="flex items-center gap-3">
        <ShieldCheck className="w-8 h-8 text-amber-500" />
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold">Platform Admin Console</h1>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Approve pending Stripe/MoMo settlements, process atomic refunds, and manage multi-tenant storefronts.
          </p>
        </div>
      </div>

      {/* Transactions */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold">Transaction Settlement Queue ({orders.length})</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {orders.map((order) => (
            <div
              key={order.orderNumber}
              className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-3"
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <span className="font-mono font-bold text-sm">{order.orderNumber}</span>
                  <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
                    {order.paymentBrand} •••• {order.paymentLast4} • {order.itemsSummary}
                  </p>
                </div>
                <span className="font-extrabold">{formatMoney(order.totalAmount, settings.currency)}</span>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2">
                <span
                  className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold ${
                    order.approvalStatus === 'APPROVED'
                      ? 'bg-emerald-500/15 text-emerald-500'
                      : order.approvalStatus === 'REFUNDED'
                        ? 'bg-rose-500/15 text-rose-500'
                        : 'bg-amber-500/15 text-amber-500'
                  }`}
                >
                  {order.approvalStatus}
                </span>

                <div className="flex gap-2">
                  {order.approvalStatus === 'PENDING_APPROVAL' && (
                    <button
                      type="button"
                      onClick={() => approveTransaction(order.orderNumber)}
                      className="min-h-[36px] px-3 rounded-xl bg-emerald-600 text-white text-xs font-bold inline-flex items-center gap-1"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      Approve
                    </button>
                  )}
                  {order.approvalStatus !== 'REFUNDED' && (
                    <button
                      type="button"
                      onClick={() => setRefundTarget(order.orderNumber)}
                      className="min-h-[36px] px-3 rounded-xl bg-rose-600/15 text-rose-500 text-xs font-bold inline-flex items-center gap-1"
                    >
                      <AlertTriangle className="w-3.5 h-3.5" />
                      Refund
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* Tenant Governance */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold">Multi-Tenant Storefronts ({tenants.length})</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {tenants.map((tenant) => (
            <div
              key={tenant.id}
              className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center justify-between gap-3"
            >
              <div>
                <p className="font-bold text-sm">{tenant.storeName}</p>
                <p className="text-xs text-alabaster-muted dark:text-obsidian-muted font-mono">
                  {tenant.subscriptionTier} • {tenant.maxSkuSlots} SKUs / {tenant.maxUnitCapacity} units • {tenant.status}
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  setTenantStatus(tenant.id, tenant.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE')
                }
                className={`min-h-[38px] px-3 rounded-xl text-xs font-bold ${
                  tenant.status === 'ACTIVE'
                    ? 'bg-rose-500/15 text-rose-500'
                    : 'bg-emerald-500/15 text-emerald-500'
                }`}
              >
                {tenant.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
              </button>
            </div>
          ))}
        </div>
      </section>

      {/* Fraud Shield Account Locks */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold">
          Fraud Shield Locked Accounts ({lockedUsers.length}) • Recent Alerts ({securityEvents.length})
        </h2>
        {lockedUsers.length === 0 ? (
          <p className="text-xs text-alabaster-muted dark:text-obsidian-muted rounded-2xl border border-alabaster-outline dark:border-obsidian-outline p-4">
            No accounts are currently frozen by Fraud Shield.
          </p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {lockedUsers.map((usr) => (
              <div
                key={usr.id}
                className="rounded-2xl border border-rose-500/30 bg-rose-500/5 p-4 flex items-center justify-between gap-3"
              >
                <div>
                  <p className="font-bold text-sm">{usr.fullName}</p>
                  <p className="text-xs font-mono text-alabaster-muted dark:text-obsidian-muted">
                    {usr.email} • Risk Score: {usr.fraudRiskScore}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => adminUnlockAccount(usr.id)}
                  className="min-h-[38px] px-3 rounded-xl bg-emerald-600 text-white text-xs font-bold"
                >
                  Unlock
                </button>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Audit Log Trail */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold">Immutable Audit Logs</h2>
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface divide-y divide-alabaster-outline dark:divide-obsidian-outline">
          {auditLogs.slice(0, 10).map((log) => (
            <div key={log.id} className="p-3.5 flex flex-wrap items-center justify-between gap-2 text-xs">
              <div>
                <span className="font-mono font-bold text-alabaster-primary dark:text-obsidian-primary mr-2">
                  {log.action}
                </span>
                <span>{log.details}</span>
              </div>
              <span className="font-mono text-alabaster-muted dark:text-obsidian-muted">
                {new Date(log.createdAt).toLocaleString()}
              </span>
            </div>
          ))}
        </div>
      </section>

      {/* Refund Reason Modal */}
      {refundTarget && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
            <h3 className="font-extrabold text-lg">Confirm Refund for {refundTarget}</h3>
            <input
              type="text"
              value={refundReason}
              onChange={(e) => setRefundReason(e.target.value)}
              placeholder="Reason for refund"
              className="w-full min-h-[46px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
            />
            <div className="flex gap-2 justify-end">
              <button
                type="button"
                onClick={() => setRefundTarget(null)}
                className="min-h-[42px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  refundTransaction(refundTarget, refundReason);
                  setRefundTarget(null);
                }}
                className="min-h-[42px] px-4 rounded-xl bg-rose-600 text-white text-xs font-bold"
              >
                Confirm Refund
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
