import { describe, expect, it } from 'vitest';
import { formatMoney, INITIAL_PRODUCTS } from '../data/seedData';
import {
  calculateOrderTotals,
  detectCardBrand,
  isValidLuhn,
  rankPersonalized,
  validateMobileMoney
} from './commerceEngine';

describe('Verve Web Commerce & Security Engine', () => {
  it('validates Stripe cards via Luhn and Mobile Money wallets', () => {
    expect(detectCardBrand('4242424242424242')).toBe('Visa');
    expect(detectCardBrand('5555555555554444')).toBe('Mastercard');
    expect(isValidLuhn('4242424242424242')).toBe(true);
    expect(isValidLuhn('4242424242424241')).toBe(false);

    expect(validateMobileMoney('123', '2468').ok).toBe(false);
    expect(validateMobileMoney('024 882 9910', '12').ok).toBe(false);
    const ok = validateMobileMoney('024 882 9910', '2468');
    expect(ok.ok).toBe(true);
    expect(ok.last4).toBe('9910');
  });

  it('computes promo discounts and LOYAL10 500-point redemption accurately', () => {
    const aura = INITIAL_PRODUCTS.find((p) => p.id === 'prod_aura_anc')!;
    const lines = [
      {
        cartItem: { id: 'c1', productId: aura.id, selectedColor: 'Obsidian', selectedSize: 'One Size', quantity: 1 },
        product: aura,
        lineTotal: aura.price
      }
    ];

    const verve15 = calculateOrderTotals(lines, 'VERVE15', 'Express Air', 0);
    expect(verve15.totalAmount).toBeCloseTo(aura.price * 0.85, 2);

    const loyalDenied = calculateOrderTotals(lines, 'LOYAL10', 'Express Air', 200);
    expect(loyalDenied.usedLoyaltyRedemption).toBe(false);
    expect(loyalDenied.discountAmount).toBe(0);

    const loyalApproved = calculateOrderTotals(lines, 'LOYAL10', 'Express Air', 650);
    expect(loyalApproved.usedLoyaltyRedemption).toBe(true);
    expect(loyalApproved.discountAmount).toBe(10);
    expect(loyalApproved.totalAmount).toBeCloseTo(aura.price - 10, 2);
  });

  it('ranks personalized recommendations using affinity or falls back to featured when disabled', () => {
    const activities = [
      { id: 'a1', productId: 'prod_aura_anc', category: 'Audio', actionType: 'VIEW' as const, weight: 2, timestamp: 1 }
    ];
    const ranked = rankPersonalized(INITIAL_PRODUCTS, activities, new Set(), true);
    expect(ranked.length).toBeGreaterThan(0);
    expect(ranked[0].product.category).toBe('Audio');

    const fallback = rankPersonalized(INITIAL_PRODUCTS, activities, new Set(), false);
    expect(fallback.every((r) => r.reason === 'Featured Editorial Pick')).toBe(true);
  });

  it('formats prices in Ghanaian Cedis (GHS)', () => {
    expect(formatMoney(100, 'GHS')).toBe('GH₵1550.00');
    expect(formatMoney(10, 'USD')).toBe('$10.00');
  });
});
