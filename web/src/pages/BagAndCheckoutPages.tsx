import React, { useState } from 'react';
import {
  ArrowLeft,
  Bookmark,
  CreditCard,
  Minus,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Smartphone,
  Tag,
  Trash2
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { formatMoney, MOBILE_MONEY_PROVIDERS } from '../data/seedData';
import { calculateOrderTotals } from '../lib/commerceEngine';
import { MobileMoneyProvider, PaymentMethodType } from '../types';

export const BagPage: React.FC = () => {
  const {
    cartLines,
    updateCartQty,
    removeCartItem,
    saveCartForLater,
    appliedPromoCode,
    applyPromoCode,
    clearPromo,
    currentUser,
    navigate,
    settings,
    showToast
  } = useVerve();

  const [promoInput, setPromoInput] = useState(appliedPromoCode);
  const totals = calculateOrderTotals(cartLines, appliedPromoCode, 'Express Air', currentUser?.loyaltyPoints ?? 0);
  const canRedeemLoyalty = (currentUser?.loyaltyPoints ?? 0) >= 500;

  if (cartLines.length === 0) {
    return (
      <div className="max-w-md mx-auto py-16 text-center space-y-4">
        <div className="w-16 h-16 rounded-2xl mx-auto flex items-center justify-center bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
          <ShoppingBag className="w-8 h-8" />
        </div>
        <h1 className="text-2xl font-extrabold">Your Bag Is Empty</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Explore curated hardware, wearables, and independent storefront drops.
        </p>
        <button
          type="button"
          onClick={() => navigate('explore')}
          className="min-h-[48px] px-6 rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-sm font-bold"
        >
          Explore Collections
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">Shopping Bag</h1>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 space-y-3.5">
          {cartLines.map((line) => (
            <div
              key={line.cartItem.id}
              className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-3.5 sm:p-4 flex gap-3.5"
            >
              <img
                src={line.product.imageUrl}
                alt={line.product.name}
                className="w-24 h-24 rounded-xl object-cover shrink-0"
              />
              <div className="flex-1 min-w-0 flex flex-col justify-between">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-[11px] font-mono uppercase text-alabaster-muted dark:text-obsidian-muted">
                      {line.product.brand}
                    </p>
                    <h3 className="font-bold text-sm sm:text-base truncate">{line.product.name}</h3>
                    <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
                      {line.cartItem.selectedColor} • {line.cartItem.selectedSize}
                    </p>
                  </div>
                  <span className="font-extrabold text-sm sm:text-base">
                    {formatMoney(line.lineTotal, settings.currency)}
                  </span>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-3">
                  <div className="inline-flex items-center rounded-xl border border-alabaster-outline dark:border-obsidian-outline">
                    <button
                      type="button"
                      aria-label="Decrease quantity"
                      onClick={() => updateCartQty(line.cartItem.id, line.cartItem.quantity - 1)}
                      className="w-9 h-9 flex items-center justify-center"
                    >
                      <Minus className="w-3.5 h-3.5" />
                    </button>
                    <span className="px-3 text-sm font-bold">{line.cartItem.quantity}</span>
                    <button
                      type="button"
                      aria-label="Increase quantity"
                      onClick={() => updateCartQty(line.cartItem.id, line.cartItem.quantity + 1)}
                      className="w-9 h-9 flex items-center justify-center"
                    >
                      <Plus className="w-3.5 h-3.5" />
                    </button>
                  </div>

                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => saveCartForLater(line)}
                      className="text-xs font-semibold text-alabaster-muted dark:text-obsidian-muted hover:text-alabaster-primary dark:hover:text-obsidian-primary inline-flex items-center gap-1 px-2 py-1"
                    >
                      <Bookmark className="w-3.5 h-3.5" />
                      Save
                    </button>
                    <button
                      type="button"
                      onClick={() => removeCartItem(line.cartItem.id)}
                      aria-label="Remove item"
                      className="text-xs font-semibold text-rose-500 inline-flex items-center gap-1 px-2 py-1"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                      Remove
                    </button>
                  </div>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Summary & Promo Panel */}
        <div className="space-y-4">
          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
            <h2 className="font-bold text-base">Promo &amp; Loyalty Rewards</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                const res = applyPromoCode(promoInput);
                showToast(res.message);
              }}
              className="flex gap-2"
            >
              <input
                type="text"
                value={promoInput}
                onChange={(e) => setPromoInput(e.target.value)}
                placeholder="VERVE15, WELCOME10, LOYAL10"
                className="flex-1 min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono uppercase focus:outline-none focus:border-alabaster-primary dark:focus:border-obsidian-primary"
              />
              <button
                type="submit"
                className="min-h-[44px] px-4 rounded-xl bg-alabaster-variant dark:bg-obsidian-variant text-sm font-bold"
              >
                Apply
              </button>
            </form>

            <div className="flex flex-wrap gap-2">
              {['VERVE15', 'WELCOME10'].map((code) => (
                <button
                  key={code}
                  type="button"
                  onClick={() => {
                    setPromoInput(code);
                    showToast(applyPromoCode(code).message);
                  }}
                  className="px-2.5 py-1.5 rounded-lg text-xs font-mono font-semibold border border-alabaster-outline dark:border-obsidian-outline inline-flex items-center gap-1"
                >
                  <Tag className="w-3 h-3" />
                  {code}
                </button>
              ))}
              {currentUser && (
                <button
                  type="button"
                  disabled={!canRedeemLoyalty}
                  onClick={() => {
                    setPromoInput('LOYAL10');
                    showToast(applyPromoCode('LOYAL10').message);
                  }}
                  className="px-2.5 py-1.5 rounded-lg text-xs font-semibold border border-amber-500/40 bg-amber-500/10 text-amber-500 disabled:opacity-40"
                >
                  Redeem 500 pts ({formatMoney(10, settings.currency)} off)
                </button>
              )}
              {appliedPromoCode && (
                <button
                  type="button"
                  onClick={() => {
                    clearPromo();
                    setPromoInput('');
                  }}
                  className="px-2.5 py-1.5 text-xs text-rose-500 font-semibold"
                >
                  Clear
                </button>
              )}
            </div>

            <div className="border-t border-alabaster-outline dark:border-obsidian-outline pt-4 space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Subtotal</span>
                <span className="font-semibold">{formatMoney(totals.subtotal, settings.currency)}</span>
              </div>
              {totals.discountAmount > 0 && (
                <div className="flex justify-between text-emerald-500 font-semibold">
                  <span>Discount ({appliedPromoCode})</span>
                  <span>-{formatMoney(totals.discountAmount, settings.currency)}</span>
                </div>
              )}
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Express Air Shipping</span>
                <span className="font-semibold">
                  {totals.shippingFee === 0 ? 'FREE' : formatMoney(totals.shippingFee, settings.currency)}
                </span>
              </div>
              <div className="flex justify-between text-base font-extrabold pt-2 border-t border-alabaster-outline dark:border-obsidian-outline">
                <span>Estimated Total</span>
                <span>{formatMoney(totals.totalAmount, settings.currency)}</span>
              </div>
            </div>

            <button
              type="button"
              onClick={() => navigate('checkout')}
              className="w-full min-h-[52px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold hover:opacity-90 transition-opacity"
            >
              Proceed to Checkout
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const CheckoutPage: React.FC = () => {
  const { currentUser, cartLines, appliedPromoCode, placeOrder, goBack, navigate, settings } = useVerve();

  const [shippingAddress, setShippingAddress] = useState(
    currentUser ? `${currentUser.savedAddress}, ${currentUser.savedCityZip}` : '418 Mercer St, Apt 6B, New York, NY 10013'
  );
  const [deliverySpeed, setDeliverySpeed] = useState('Express Air');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethodType>('STRIPE_CARD');
  const [useSavedCard, setUseSavedCard] = useState(true);
  const [cardHolder, setCardHolder] = useState(currentUser?.fullName ?? 'Alex Morgan');
  const [cardNumber, setCardNumber] = useState('');
  const [cardExpiry, setCardExpiry] = useState('');
  const [cardCvc, setCardCvc] = useState('');
  const [momoProvider, setMomoProvider] = useState<MobileMoneyProvider>('MTN_MOMO');
  const [momoPhone, setMomoPhone] = useState('024 882 9910');
  const [momoPin, setMomoPin] = useState('');
  const [error, setError] = useState<string | null>(null);

  const totals = calculateOrderTotals(cartLines, appliedPromoCode, deliverySpeed, currentUser?.loyaltyPoints ?? 0);

  if (!currentUser) {
    return (
      <div className="max-w-md mx-auto py-14 text-center space-y-4">
        <h1 className="text-2xl font-extrabold">Sign In to Checkout</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Authenticate with your Verve account to authorize Stripe or Mobile Money payments.
        </p>
        <button
          type="button"
          onClick={() => navigate('login')}
          className="min-h-[48px] px-6 rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Go to Sign In
        </button>
      </div>
    );
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const res = placeOrder({
      shippingAddress,
      deliverySpeed,
      paymentMethod,
      cardHolder,
      cardNumber,
      cardExpiry,
      cardCvc,
      useSavedCard,
      momoProvider,
      momoPhone,
      momoPin
    });
    if (!res.ok) {
      setError(res.error ?? 'Payment could not be authorized');
      return;
    }
    navigate('orders', res.order?.orderNumber ?? null);
  };

  return (
    <div className="space-y-6">
      <button
        type="button"
        onClick={goBack}
        className="min-h-[44px] inline-flex items-center gap-2 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Bag
      </button>

      <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">Fast Secure Checkout</h1>

      <form onSubmit={handleSubmit} className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 space-y-5">
          {/* Shipping */}
          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-3">
            <h2 className="font-bold text-base">1. Shipping Destination</h2>
            <input
              type="text"
              required
              value={shippingAddress}
              onChange={(e) => setShippingAddress(e.target.value)}
              className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
            />
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 pt-1">
              {[
                { name: 'Express Air', sub: `Free over ${formatMoney(200, settings.currency)}` },
                { name: 'Same-Day Courier', sub: `${formatMoney(24, settings.currency)} • Today` },
                { name: 'Standard Ground', sub: 'Free • 2–3 days' }
              ].map((sp) => (
                <button
                  key={sp.name}
                  type="button"
                  onClick={() => setDeliverySpeed(sp.name)}
                  className={`p-3 rounded-xl border text-left transition-colors ${
                    deliverySpeed === sp.name
                      ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/10 dark:bg-obsidian-primary/15'
                      : 'border-alabaster-outline dark:border-obsidian-outline'
                  }`}
                >
                  <p className="font-bold text-xs">{sp.name}</p>
                  <p className="text-[11px] text-alabaster-muted dark:text-obsidian-muted">{sp.sub}</p>
                </button>
              ))}
            </div>
          </div>

          {/* Payment Method */}
          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
            <h2 className="font-bold text-base">2. Payment Gateway</h2>
            <div className="grid grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => setPaymentMethod('STRIPE_CARD')}
                className={`min-h-[48px] px-4 rounded-xl border font-bold text-sm inline-flex items-center justify-center gap-2 ${
                  paymentMethod === 'STRIPE_CARD'
                    ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/12 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary'
                    : 'border-alabaster-outline dark:border-obsidian-outline'
                }`}
              >
                <CreditCard className="w-4 h-4" />
                Stripe Card
              </button>
              <button
                type="button"
                onClick={() => setPaymentMethod('MOBILE_MONEY')}
                className={`min-h-[48px] px-4 rounded-xl border font-bold text-sm inline-flex items-center justify-center gap-2 ${
                  paymentMethod === 'MOBILE_MONEY'
                    ? 'border-amber-500 bg-amber-500/12 text-amber-500'
                    : 'border-alabaster-outline dark:border-obsidian-outline'
                }`}
              >
                <Smartphone className="w-4 h-4" />
                Mobile Money
              </button>
            </div>

            {paymentMethod === 'STRIPE_CARD' ? (
              <div className="space-y-3">
                <label className="flex items-center gap-2.5 text-sm font-semibold cursor-pointer">
                  <input
                    type="checkbox"
                    checked={useSavedCard}
                    onChange={(e) => setUseSavedCard(e.target.checked)}
                    className="w-4 h-4 accent-obsidian-primary"
                  />
                  Use saved vault card ({currentUser.defaultCardBrand} •••• {currentUser.defaultCardLast4})
                </label>

                {!useSavedCard && (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
                    <input
                      type="text"
                      placeholder="Cardholder Name"
                      value={cardHolder}
                      onChange={(e) => setCardHolder(e.target.value)}
                      className="sm:col-span-2 min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
                    />
                    <input
                      type="text"
                      placeholder="Card Number (Luhn verified)"
                      value={cardNumber}
                      onChange={(e) => setCardNumber(e.target.value)}
                      className="sm:col-span-2 min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
                    />
                    <input
                      type="text"
                      placeholder="MM/YY"
                      value={cardExpiry}
                      onChange={(e) => setCardExpiry(e.target.value)}
                      className="min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
                    />
                    <input
                      type="password"
                      placeholder="CVC"
                      value={cardCvc}
                      onChange={(e) => setCardCvc(e.target.value)}
                      className="min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
                    />
                  </div>
                )}
              </div>
            ) : (
              <div className="space-y-3">
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                  {MOBILE_MONEY_PROVIDERS.map((prov) => (
                    <button
                      key={prov.id}
                      type="button"
                      onClick={() => setMomoProvider(prov.id)}
                      className={`min-h-[44px] px-3 rounded-xl border text-xs font-bold ${
                        momoProvider === prov.id
                          ? 'border-amber-500 bg-amber-500/15 text-amber-500'
                          : 'border-alabaster-outline dark:border-obsidian-outline'
                      }`}
                    >
                      {prov.label}
                    </button>
                  ))}
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <input
                    type="tel"
                    placeholder="Mobile Wallet Number"
                    value={momoPhone}
                    onChange={(e) => setMomoPhone(e.target.value)}
                    className="min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
                  />
                  <input
                    type="password"
                    maxLength={4}
                    placeholder="4-digit Approval PIN"
                    value={momoPin}
                    onChange={(e) => setMomoPin(e.target.value)}
                    className="min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
                  />
                </div>
              </div>
            )}
          </div>

          {error && (
            <div className="p-3.5 rounded-xl bg-rose-500/12 border border-rose-500/30 text-rose-500 text-sm font-semibold">
              {error}
            </div>
          )}
        </div>

        {/* Summary */}
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 h-fit space-y-4">
          <h2 className="font-bold text-base">Order Summary</h2>
          <div className="space-y-2 text-xs">
            {cartLines.map((l) => (
              <div key={l.cartItem.id} className="flex justify-between gap-2">
                <span className="truncate">
                  {l.cartItem.quantity}x {l.product.name}
                </span>
                <span className="font-semibold shrink-0">{formatMoney(l.lineTotal, settings.currency)}</span>
              </div>
            ))}
          </div>
          <div className="border-t border-alabaster-outline dark:border-obsidian-outline pt-3 space-y-1.5 text-sm">
            <div className="flex justify-between">
              <span className="text-alabaster-muted dark:text-obsidian-muted">Subtotal</span>
              <span>{formatMoney(totals.subtotal, settings.currency)}</span>
            </div>
            {totals.discountAmount > 0 && (
              <div className="flex justify-between text-emerald-500">
                <span>Discount</span>
                <span>-{formatMoney(totals.discountAmount, settings.currency)}</span>
              </div>
            )}
            <div className="flex justify-between">
              <span className="text-alabaster-muted dark:text-obsidian-muted">Shipping</span>
              <span>{totals.shippingFee === 0 ? 'FREE' : formatMoney(totals.shippingFee, settings.currency)}</span>
            </div>
            <div className="flex justify-between font-extrabold text-lg pt-2 border-t border-alabaster-outline dark:border-obsidian-outline">
              <span>Total</span>
              <span>{formatMoney(totals.totalAmount, settings.currency)}</span>
            </div>
          </div>

          <button
            type="submit"
            className="w-full min-h-[54px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold inline-flex items-center justify-center gap-2"
          >
            <ShieldCheck className="w-5 h-5" />
            Authorize {formatMoney(totals.totalAmount, settings.currency)}
          </button>
        </div>
      </form>
    </div>
  );
};
