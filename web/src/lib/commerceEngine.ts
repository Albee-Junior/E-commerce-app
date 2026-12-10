import { CartLineItem, Product, RecommendedProduct, UserActivity } from '../types';

export function detectCardBrand(rawNumber: string): 'Visa' | 'Mastercard' | 'Amex' | 'Card' {
  const digits = rawNumber.replace(/\D/g, '');
  if (digits.startsWith('4')) return 'Visa';
  if (/^5[1-5]/.test(digits) || /^2[2-7]/.test(digits)) return 'Mastercard';
  if (digits.startsWith('34') || digits.startsWith('37')) return 'Amex';
  return 'Card';
}

export function isValidLuhn(rawNumber: string): boolean {
  const digits = rawNumber.replace(/\D/g, '');
  if (digits.length < 13 || digits.length > 19) return false;
  let sum = 0;
  let doubleNext = false;
  for (let i = digits.length - 1; i >= 0; i--) {
    let n = Number(digits[i]);
    if (doubleNext) {
      n *= 2;
      if (n > 9) n -= 9;
    }
    sum += n;
    doubleNext = !doubleNext;
  }
  return sum % 10 === 0;
}

export function validateMobileMoney(phone: string, pin: string): { ok: boolean; last4: string; error?: string } {
  const digits = phone.replace(/\D/g, '');
  if (digits.length < 9 || digits.length > 15) {
    return { ok: false, last4: '', error: 'Enter a valid 9–15 digit Mobile Money number' };
  }
  if (!/^\d{4}$/.test(pin.trim())) {
    return { ok: false, last4: '', error: 'Enter your 4-digit Mobile Money approval PIN' };
  }
  return { ok: true, last4: digits.slice(-4) };
}

export function calculateOrderTotals(
  cartLines: CartLineItem[],
  promoCode: string,
  deliverySpeed: string,
  userLoyaltyPoints: number
): {
  subtotal: number;
  discountAmount: number;
  shippingFee: number;
  totalAmount: number;
  usedLoyaltyRedemption: boolean;
} {
  const subtotal = cartLines.reduce((sum, l) => sum + l.product.price * l.cartItem.quantity, 0);
  const code = promoCode.trim().toUpperCase();
  const usedLoyaltyRedemption = code === 'LOYAL10' && userLoyaltyPoints >= 500;

  let discountAmount = 0;
  if (usedLoyaltyRedemption) {
    discountAmount = Math.min(10, subtotal);
  } else if (code === 'VERVE15') {
    discountAmount = Number((subtotal * 0.15).toFixed(2));
  } else if (code === 'WELCOME10') {
    discountAmount = Number((subtotal * 0.1).toFixed(2));
  }

  let shippingFee = 0;
  if (deliverySpeed === 'Same-Day Courier') shippingFee = 24;
  else if (deliverySpeed === 'Express Air') shippingFee = subtotal >= 200 ? 0 : 14;

  const totalAmount = Math.max(1, Number((subtotal - discountAmount + shippingFee).toFixed(2)));
  return { subtotal, discountAmount, shippingFee, totalAmount, usedLoyaltyRedemption };
}

export function rankPersonalized(
  products: Product[],
  activities: UserActivity[],
  cartProductIds: Set<string>,
  personalizedEnabled: boolean
): RecommendedProduct[] {
  if (!personalizedEnabled || activities.length === 0) {
    return products
      .filter((p) => p.isFeatured)
      .slice(0, 6)
      .map((product) => ({
        product,
        matchScore: 90,
        reason: 'Featured Editorial Pick'
      }));
  }

  const categoryWeights = new Map<string, number>();
  const tagWeights = new Map<string, number>();
  const prodMap = new Map(products.map((p) => [p.id, p]));

  activities.forEach((act) => {
    categoryWeights.set(act.category, (categoryWeights.get(act.category) ?? 0) + act.weight);
    const p = prodMap.get(act.productId);
    if (p) {
      p.tags.forEach((t) => {
        tagWeights.set(t, (tagWeights.get(t) ?? 0) + act.weight);
      });
    }
  });

  const maxCat = Math.max(1, ...Array.from(categoryWeights.values()));
  return products
    .map((product) => {
      const catAffinity = ((categoryWeights.get(product.category) ?? 0) / maxCat) * 28;
      const tagAffinity = product.tags.reduce((acc, t) => acc + Math.min(8, tagWeights.get(t) ?? 0), 0);
      const inCartPenalty = cartProductIds.has(product.id) ? -6 : 4;
      const rawScore = Math.round(70 + catAffinity + Math.min(18, tagAffinity) + inCartPenalty + product.rating);
      const matchScore = Math.min(99, Math.max(74, rawScore));
      const reason =
        (categoryWeights.get(product.category) ?? 0) > 0
          ? `Because you explored ${product.category}`
          : 'Curated for your style profile';
      return { product, matchScore, reason };
    })
    .sort((a, b) => b.matchScore - a.matchScore)
    .slice(0, 6);
}
