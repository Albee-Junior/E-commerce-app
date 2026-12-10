import {
  AuditLog,
  CurrencyCode,
  EmailDispatchRecord,
  MobileMoneyProvider,
  Order,
  Product,
  ProductReview,
  SecurityEvent,
  StoragePlanSpec,
  SupportMessage,
  Tenant,
  User
} from '../types';
import { hashPasswordWithSalt } from '../lib/securityEngine';

export const LEGAL_POLICIES = {
  termsVersion: '2026.1',
  privacyVersion: '2026.1',
  effectiveDate: 'December 10, 2026',
  privacySections: [
    {
      title: '1. Information We Collect',
      body: 'Verve collects the account details you provide during registration (name, email address, shipping address, and storefront name if registering as a Merchant), order history, tokenized payment metadata (last 4 card digits or Mobile Money wallet suffix—never raw card numbers or PINs), and in-app browsing activity used to personalize product recommendations.'
    },
    {
      title: '2. Multi-Tenant Storefront Data',
      body: 'When you purchase from an independent Merchant Store on Verve, your shipping destination and order items are shared only with that fulfilling store and platform settlement administrators. Merchants cannot view your credentials, saved payment vault tokens, or purchases from other storefronts.'
    },
    {
      title: '3. Payments & Settlement Security',
      body: 'Card transactions are tokenized through Stripe TLS gateways and Mobile Money authorizations require per-transaction OTP/PIN confirmation. Platform administrators verify pending settlements before shipment release and maintain immutable audit logs for refunds and dispute resolution.'
    },
    {
      title: '4. Your Privacy Controls & Data Rights',
      body: 'You may update your delivery address, opt in or out of marketing notifications, toggle personalized recommendations, or review accepted policy versions at any time inside Settings and Profile.'
    }
  ],
  termsSections: [
    {
      title: '1. Acceptance of Terms',
      body: 'By creating a Verve account or launching a merchant storefront, you agree to be bound by these Terms of Service and our Privacy Policy (v2026.1). Accounts cannot be registered without explicit acceptance of both policies.'
    },
    {
      title: '2. Orders, Approvals & Refunds',
      body: 'All orders placed via Stripe Card or Mobile Money enter a PENDING_APPROVAL verification state prior to carrier dispatch. Platform Administrators may approve eligible transactions or issue full refunds—automatically restoring product inventory—in cases of cancellation, stock discrepancy, or payment dispute.'
    },
    {
      title: '3. Merchant Storefronts & Storage Subscriptions',
      body: 'Registered Merchants receive a Starter workspace (5 SKU slots / 50 unit capacity) and may subscribe to Growth Pro (25 SKUs / 500 units) or Enterprise Scale (100 SKUs / 5,000 units) tiers. Merchants are responsible for accurate stock counts, authentic product descriptions, and timely fulfillment. Violating stores may be suspended by Platform Admin.'
    },
    {
      title: '4. Loyalty Rewards & Promotional Codes',
      body: 'Verve members earn 10 loyalty points per $1 USD spent on completed orders. Points have no cash value outside Verve checkout redemptions and may be revoked if the underlying order is refunded.'
    }
  ]
};

export const STORAGE_PLANS: StoragePlanSpec[] = [
  {
    tierCode: 'STARTER',
    title: 'Starter Store',
    maxSkus: 5,
    maxUnits: 50,
    monthlyFeeUsd: 0,
    description: 'Included on merchant onboarding with 2 starter SKUs.'
  },
  {
    tierCode: 'PRO',
    title: 'Growth Pro',
    maxSkus: 25,
    maxUnits: 500,
    monthlyFeeUsd: 29,
    description: 'Expand inventory to 25 SKUs & 500 total units.'
  },
  {
    tierCode: 'ENTERPRISE',
    title: 'Enterprise Scale',
    maxSkus: 100,
    maxUnits: 5000,
    monthlyFeeUsd: 99,
    description: 'High-volume warehouse quota for multi-line labels.'
  }
];

export const MOBILE_MONEY_PROVIDERS: {
  id: MobileMoneyProvider;
  label: string;
  shortLabel: string;
  accent: string;
}[] = [
  { id: 'MTN_MOMO', label: 'MTN MoMo', shortLabel: 'MTN', accent: '#F5A623' },
  { id: 'TELECEL_CASH', label: 'Telecel Cash', shortLabel: 'Telecel', accent: '#FF5C6C' },
  { id: 'AIRTELTIGO', label: 'AirtelTigo Money', shortLabel: 'AT Money', accent: '#4F7BFF' },
  { id: 'MPESA', label: 'M-Pesa', shortLabel: 'M-Pesa', accent: '#2EE6A6' }
];

export const CURRENCY_META: Record<CurrencyCode, { symbol: string; rate: number }> = {
  USD: { symbol: '$', rate: 1.0 },
  GHS: { symbol: 'GH₵', rate: 15.5 },
  EUR: { symbol: '€', rate: 0.92 },
  GBP: { symbol: '£', rate: 0.79 }
};

export function formatMoney(usdAmount: number, currency: CurrencyCode = 'USD'): string {
  const { symbol, rate } = CURRENCY_META[currency];
  return `${symbol}${(usdAmount * rate).toFixed(2)}`;
}

export const INITIAL_TENANTS: Tenant[] = [
  {
    id: 'tenant_verve_flagship',
    ownerUserId: 'user_admin_01',
    storeName: 'Verve Flagship',
    slug: 'verve-flagship',
    subscriptionTier: 'ENTERPRISE',
    maxSkuSlots: 100,
    maxUnitCapacity: 5000,
    monthlyFeeUsd: 99,
    status: 'ACTIVE'
  },
  {
    id: 'tenant_studio_kuro',
    ownerUserId: 'user_merchant_01',
    storeName: 'Studio Kuro',
    slug: 'studio-kuro',
    subscriptionTier: 'STARTER',
    maxSkuSlots: 5,
    maxUnitCapacity: 50,
    monthlyFeeUsd: 0,
    status: 'ACTIVE'
  }
];

const now = Date.now();

export const INITIAL_USERS: User[] = [
  {
    id: 'user_demo_01',
    fullName: 'Alex Morgan',
    email: 'alex.morgan@verve.shop',
    passwordHash: hashPasswordWithSalt('Verve2026!', 'seed_alex_v2'),
    role: 'CUSTOMER',
    tenantId: null,
    tier: 'VERVE BLACK',
    loyaltyPoints: 650,
    acceptedTermsVersion: '2026.1',
    acceptedPrivacyVersion: '2026.1',
    consentAcceptedAt: now - 86_400_000 * 7,
    marketingOptIn: true,
    savedAddress: '418 Mercer St, Apt 6B',
    savedCityZip: 'New York, NY 10013',
    phone: '+1 (212) 555-0194',
    defaultCardLast4: '4242',
    defaultCardBrand: 'Visa',
    authProvider: 'PASSWORD',
    googleSubjectId: null,
    emailVerified: true,
    ownershipVerified: true,
    trustedDeviceFingerprint: '',
    failedLoginAttempts: 0,
    lockedUntil: null,
    fraudRiskScore: 4,
    accountLocked: false
  },
  {
    id: 'user_merchant_01',
    fullName: 'Kenji Sato',
    email: 'merchant@verve.shop',
    passwordHash: hashPasswordWithSalt('Merchant2026!', 'seed_merch_v2'),
    role: 'MERCHANT',
    tenantId: 'tenant_studio_kuro',
    tier: 'STARTER STORE',
    loyaltyPoints: 320,
    acceptedTermsVersion: '2026.1',
    acceptedPrivacyVersion: '2026.1',
    consentAcceptedAt: now - 86_400_000 * 14,
    marketingOptIn: false,
    savedAddress: '742 Crosby St, Studio 3',
    savedCityZip: 'New York, NY 10012',
    phone: '+1 (212) 555-0142',
    defaultCardLast4: '4242',
    defaultCardBrand: 'Visa',
    authProvider: 'PASSWORD',
    googleSubjectId: null,
    emailVerified: true,
    ownershipVerified: true,
    trustedDeviceFingerprint: '',
    failedLoginAttempts: 0,
    lockedUntil: null,
    fraudRiskScore: 5,
    accountLocked: false
  },
  {
    id: 'user_admin_01',
    fullName: 'Platform Admin',
    email: 'admin@verve.shop',
    passwordHash: hashPasswordWithSalt('VerveAdmin2026!', 'seed_admin_v2'),
    role: 'ADMIN',
    tenantId: 'tenant_verve_flagship',
    tier: 'PLATFORM ADMIN',
    loyaltyPoints: 1200,
    acceptedTermsVersion: '2026.1',
    acceptedPrivacyVersion: '2026.1',
    consentAcceptedAt: now - 86_400_000 * 30,
    marketingOptIn: false,
    savedAddress: '100 Greene St, HQ Suite',
    savedCityZip: 'New York, NY 10012',
    phone: '+1 (212) 555-0100',
    defaultCardLast4: '4242',
    defaultCardBrand: 'Visa',
    authProvider: 'PASSWORD',
    googleSubjectId: null,
    emailVerified: true,
    ownershipVerified: true,
    trustedDeviceFingerprint: '',
    failedLoginAttempts: 0,
    lockedUntil: null,
    fraudRiskScore: 0,
    accountLocked: false
  }
];

export const INITIAL_PRODUCTS: Product[] = [
  {
    id: 'prod_aura_anc',
    tenantId: 'tenant_verve_flagship',
    name: 'Aura Studio ANC',
    brand: 'Verve Acoustics',
    category: 'Audio',
    price: 349,
    originalPrice: 420,
    rating: 4.9,
    reviewCount: 418,
    stockCount: 14,
    description:
      'Reference-grade planar magnetic wireless headphones milled from anodized aluminum with adaptive 48dB noise cancellation and 44-hour battery endurance.',
    highlights: ['48dB Hybrid ANC', '40mm Beryllium Drivers', 'Lossless USB-C DAC', 'Multipoint Bluetooth 5.4'],
    colors: ['Obsidian', 'Titanium', 'Warm Sand'],
    sizes: ['One Size'],
    imageUrl: '/images/img_prod_audio.jpg',
    accentHex: '#4F7BFF',
    isFeatured: true,
    tags: ['audio', 'anc', 'wireless', 'studio', 'aluminum', 'travel']
  },
  {
    id: 'prod_chrono_ti',
    tenantId: 'tenant_verve_flagship',
    name: 'Chrono S4 Titanium',
    brand: 'Verve Horology',
    category: 'Wearables',
    price: 429,
    originalPrice: 499,
    rating: 4.8,
    reviewCount: 312,
    stockCount: 9,
    description:
      'Grade-5 brushed titanium chassis with sapphire crystal LTPO AMOLED display, dual-frequency GPS, ECG telemetry, and 10-day expedition battery.',
    highlights: ['Grade-5 Titanium', 'Sapphire Crystal', '10-Day Battery', '100m Water Resistant'],
    colors: ['Brushed Slate', 'Graphite', 'Bronze'],
    sizes: ['42mm', '46mm'],
    imageUrl: '/images/img_prod_watch.jpg',
    accentHex: '#F5A623',
    isFeatured: true,
    tags: ['watch', 'titanium', 'fitness', 'wearable', 'gps', 'luxury']
  },
  {
    id: 'prod_aero_knit',
    tenantId: 'tenant_verve_flagship',
    name: 'Aero Knit Runner',
    brand: 'Verve Lab',
    category: 'Footwear',
    price: 215,
    originalPrice: null,
    rating: 4.9,
    reviewCount: 264,
    stockCount: 22,
    description:
      'Single-piece 3D engineered merino-nylon knit upper paired with nitrogen-infused Pebax propulsion foam for effortless urban mileage.',
    highlights: ['Nitrogen Pebax Midsole', '3D Merino Knit', '218g Featherweight', 'Carbon Torsion Plate'],
    colors: ['Obsidian/Cream', 'Ash/Cobalt', 'Chalk'],
    sizes: ['US 8', 'US 9', 'US 10', 'US 11', 'US 12'],
    imageUrl: '/images/img_prod_sneaker.jpg',
    accentHex: '#2EE6A6',
    isFeatured: true,
    tags: ['sneaker', 'running', 'knit', 'footwear', 'athleisure', 'lightweight']
  },
  {
    id: 'prod_pulse_buds',
    tenantId: 'tenant_verve_flagship',
    name: 'Pulse Air Pro Earbuds',
    brand: 'Verve Acoustics',
    category: 'Audio',
    price: 189,
    originalPrice: 229,
    rating: 4.7,
    reviewCount: 520,
    stockCount: 35,
    description:
      'Pocket-sized spatial audio monitors with custom acoustic vents, wireless Qi2 charging case, and IP55 sweat resilience.',
    highlights: ['Spatial Head Tracking', '32h Total Battery', 'Qi2 MagCharge', 'IP55 Rated'],
    colors: ['Matte Black', 'Glacier Silver'],
    sizes: ['One Size'],
    imageUrl: '/images/img_prod_audio.jpg',
    accentHex: '#60A5FA',
    isFeatured: false,
    tags: ['audio', 'earbuds', 'wireless', 'fitness', 'travel']
  },
  {
    id: 'prod_halo_ring',
    tenantId: 'tenant_verve_flagship',
    name: 'Halo Biometric Ring',
    brand: 'Verve Horology',
    category: 'Wearables',
    price: 299,
    originalPrice: null,
    rating: 4.8,
    reviewCount: 198,
    stockCount: 16,
    description:
      'Ultra-thin PVD titanium sleep, recovery, and HRV ring weighing just 2.8 grams with zero subscription fees.',
    highlights: ['2.8g Titanium Shell', 'Sleep & HRV Insights', '7-Day Charge', 'No Subscription'],
    colors: ['Stealth Black', 'Raw Titanium', 'Champagne'],
    sizes: ['Size 7', 'Size 8', 'Size 9', 'Size 10', 'Size 11'],
    imageUrl: '/images/img_prod_watch.jpg',
    accentHex: '#34D399',
    isFeatured: false,
    tags: ['wearable', 'titanium', 'recovery', 'sleep', 'minimal']
  },
  {
    id: 'prod_strata_coat',
    tenantId: 'tenant_verve_flagship',
    name: 'Strata 3L Tech Shell',
    brand: 'Verve Atelier',
    category: 'Apparel',
    price: 310,
    originalPrice: 375,
    rating: 4.9,
    reviewCount: 141,
    stockCount: 11,
    description:
      'Seam-taped Japanese 3-layer waterproof breathable membrane jacket with magnetic storm placket and laser-cut ventilation.',
    highlights: ['28,000mm Waterproof', 'Fidlock Magnetic Zip', 'Packable Hood', 'Taped Seams'],
    colors: ['Charcoal', 'Deep Navy', 'Stone'],
    sizes: ['S', 'M', 'L', 'XL'],
    imageUrl: '/images/img_hero_editorial.jpg',
    accentHex: '#818CF8',
    isFeatured: true,
    tags: ['apparel', 'jacket', 'waterproof', 'urban', 'minimal', 'travel']
  },
  {
    id: 'prod_monolith_dock',
    tenantId: 'tenant_verve_flagship',
    name: 'Monolith 140W GaN Dock',
    brand: 'Verve Objects',
    category: 'Home Tech',
    price: 149,
    originalPrice: 179,
    rating: 4.8,
    reviewCount: 307,
    stockCount: 27,
    description:
      'Architectural CNC-machined desk charging hub featuring 4 USB-C PD 3.1 ports and an angled Qi2 magnetic standby pad.',
    highlights: ['140W GaN Fast Charge', 'Qi2 Magnetic Stand', 'Solid Aluminum Body', 'OLED Wattage Meter'],
    colors: ['Space Gray', 'Silver'],
    sizes: ['One Size'],
    imageUrl: '/images/img_hero_editorial.jpg',
    accentHex: '#38BDF8',
    isFeatured: false,
    tags: ['home', 'desk', 'charger', 'aluminum', 'minimal']
  },
  {
    id: 'prod_drift_slip',
    tenantId: 'tenant_verve_flagship',
    name: 'Drift Recovery Mule',
    brand: 'Verve Lab',
    category: 'Footwear',
    price: 135,
    originalPrice: null,
    rating: 4.6,
    reviewCount: 184,
    stockCount: 30,
    description:
      'Sculpted bio-EVA recovery silhouette engineered for post-training arch decompression and indoor-outdoor versatility.',
    highlights: ['Dual-Density Bio-EVA', '360° Airflow Channels', 'Anti-Slip Vibram Outsole', 'Washable'],
    colors: ['Onyx', 'Bone'],
    sizes: ['US 8', 'US 9', 'US 10', 'US 11'],
    imageUrl: '/images/img_prod_sneaker.jpg',
    accentHex: '#A78BFA',
    isFeatured: false,
    tags: ['footwear', 'recovery', 'minimal', 'comfort']
  },
  {
    id: 'prod_kinetix_hoodie',
    tenantId: 'tenant_verve_flagship',
    name: 'Kinetix Merino Pullover',
    brand: 'Verve Atelier',
    category: 'Apparel',
    price: 175,
    originalPrice: null,
    rating: 4.8,
    reviewCount: 229,
    stockCount: 19,
    description:
      'Heavyweight 420gsm Australian merino-interlock hoodie with articulated raglan shoulders and concealed passport pocket.',
    highlights: ['420gsm Merino Blend', 'Odor Resistant', 'Hidden Zip Pocket', 'Pre-Shrunk Cut'],
    colors: ['Obsidian', 'Heather Ash', 'Espresso'],
    sizes: ['S', 'M', 'L', 'XL'],
    imageUrl: '/images/img_hero_editorial.jpg',
    accentHex: '#FBBF24',
    isFeatured: false,
    tags: ['apparel', 'merino', 'athleisure', 'travel', 'comfort']
  },
  {
    id: 'prod_sonos_lamp',
    tenantId: 'tenant_verve_flagship',
    name: 'Lumen Ambient Speaker',
    brand: 'Verve Objects',
    category: 'Home Tech',
    price: 259,
    originalPrice: 295,
    rating: 4.9,
    reviewCount: 165,
    stockCount: 8,
    description:
      'Warm 2700K dimmable borosilicate glass lantern housing a 360-degree omnidirectional woofer and AirPlay 2 / Wi-Fi streaming.',
    highlights: ['360° Spatial Sound', 'Borosilicate Diffuser', '24h Portable Battery', 'Wi-Fi + BT 5.4'],
    colors: ['Smoked Glass', 'Amber Brass'],
    sizes: ['One Size'],
    imageUrl: '/images/img_prod_audio.jpg',
    accentHex: '#F59E0B',
    isFeatured: false,
    tags: ['home', 'audio', 'speaker', 'ambient', 'luxury']
  },
  {
    id: 'prod_nomad_folio',
    tenantId: 'tenant_verve_flagship',
    name: 'Nomad MagSafe Folio',
    brand: 'Verve Objects',
    category: 'Accessories',
    price: 89,
    originalPrice: 110,
    rating: 4.7,
    reviewCount: 412,
    stockCount: 45,
    description:
      'Full-grain Italian vegetable-tanned leather tech organizer with RFID shielding, magnetic cable keepers, and AirTag sleeve.',
    highlights: ['Full-Grain Leather', 'RFID Shielding', 'Microfiber Lining', 'Magnetic Closure'],
    colors: ['Midnight', 'Cognac'],
    sizes: ['One Size'],
    imageUrl: '/images/img_prod_watch.jpg',
    accentHex: '#FB7185',
    isFeatured: false,
    tags: ['accessories', 'leather', 'travel', 'edc', 'minimal']
  },
  {
    id: 'prod_apex_sling',
    tenantId: 'tenant_verve_flagship',
    name: 'Apex Dyneema Sling 4L',
    brand: 'Verve Atelier',
    category: 'Accessories',
    price: 145,
    originalPrice: null,
    rating: 4.9,
    reviewCount: 276,
    stockCount: 17,
    description:
      'Featherweight weatherproof crossbody sling crafted from ripstop Dyneema composite with YKK AquaGuard zippers.',
    highlights: ['Dyneema Composite', 'YKK AquaGuard Zips', 'Quick-Release Buckle', 'Fits 11" Tablet'],
    colors: ['Stealth Black', 'Coyote'],
    sizes: ['4L'],
    imageUrl: '/images/img_hero_editorial.jpg',
    accentHex: '#2EE6A6',
    isFeatured: false,
    tags: ['accessories', 'bag', 'travel', 'edc', 'waterproof']
  },
  {
    id: 'prod_kuro_lamp',
    tenantId: 'tenant_studio_kuro',
    name: 'Studio Kuro Task Lamp',
    brand: 'Studio Kuro',
    category: 'Home Tech',
    price: 185,
    originalPrice: 220,
    rating: 4.9,
    reviewCount: 19,
    stockCount: 12,
    description: 'CNC-milled aluminum desk lamp with warm-to-daylight CRI 97+ capacitive dimming.',
    highlights: ['Anodized Aluminum', 'CRI 97+', 'Touch Dimmer'],
    colors: ['Matte Black', 'Brushed Silver'],
    sizes: ['One Size'],
    imageUrl: '/images/img_hero_editorial.jpg',
    accentHex: '#4F7BFF',
    isFeatured: false,
    tags: ['home', 'desk', 'lighting']
  },
  {
    id: 'prod_kuro_dac',
    tenantId: 'tenant_studio_kuro',
    name: 'Kuro Portable Hi-Res DAC',
    brand: 'Studio Kuro',
    category: 'Audio',
    price: 210,
    originalPrice: null,
    rating: 4.8,
    reviewCount: 14,
    stockCount: 10,
    description: 'Balanced 4.4mm pocket headphone amplifier with dual ESS Reference converters.',
    highlights: ['32-bit/384kHz', 'USB-C', '14h Battery'],
    colors: ['Obsidian'],
    sizes: ['One Size'],
    imageUrl: '/images/img_prod_audio.jpg',
    accentHex: '#2EE6A6',
    isFeatured: false,
    tags: ['audio', 'dac', 'hi-res']
  }
];

export const INITIAL_REVIEWS: ProductReview[] = [
  {
    id: 'rev_01',
    productId: 'prod_aura_anc',
    authorName: 'Maya L.',
    rating: 5,
    comment: 'Sub-bass extension and aluminum build feel genuinely reference-class. ANC silenced a 9-hour flight effortlessly.',
    createdAt: now - 172_000_000
  },
  {
    id: 'rev_02',
    productId: 'prod_chrono_ti',
    authorName: 'Devon R.',
    rating: 5,
    comment: 'Sapphire crystal hasn’t picked up a single mark after alpine climbing, and 10-day battery is accurate.',
    createdAt: now - 120_000_000
  },
  {
    id: 'rev_03',
    productId: 'prod_aero_knit',
    authorName: 'Sora M.',
    rating: 5,
    comment: 'Featherlight bounce and breathable merino upper right out of the box.',
    createdAt: now - 95_000_000
  }
];

export const INITIAL_ORDERS: Order[] = [
  {
    orderNumber: 'VRV-88412',
    userId: 'user_demo_01',
    tenantId: 'tenant_verve_flagship',
    totalAmount: 564,
    subtotal: 564,
    shippingFee: 0,
    discountAmount: 0,
    status: 'IN_TRANSIT',
    approvalStatus: 'APPROVED',
    approvedByAdminId: 'user_admin_01',
    refundReason: null,
    refundedAt: null,
    paymentMethod: 'STRIPE_CARD',
    paymentBrand: 'Visa',
    paymentLast4: '4242',
    trackingCode: '1Z999AA1019482716',
    carrier: 'Verve Priority Air',
    estimatedDelivery: 'Tomorrow, 2:00 PM - 5:00 PM',
    shippingAddress: '418 Mercer St, Apt 6B, New York, NY 10013',
    stripePaymentIntentId: 'pi_3Qx849VerVeSeed92',
    itemsSummary: 'Aura Studio ANC (Obsidian) • Aero Knit Runner (US 10)',
    createdAt: now - 86_400_000,
    updatedAt: now - 7_200_000,
    timeline: [
      {
        id: 'ev_1',
        stage: 'PLACED',
        title: 'Order Confirmed',
        location: 'Stripe Verified • NYC',
        description: 'Payment authorized via Visa •••• 4242',
        timestamp: now - 86_400_000,
        isCompleted: true
      },
      {
        id: 'ev_2',
        stage: 'PACKED',
        title: 'Packed at Fulfillment Hub',
        location: 'Newark Automated Depot, NJ',
        description: 'Quality checked and sealed in recyclable protective box',
        timestamp: now - 54_000_000,
        isCompleted: true
      },
      {
        id: 'ev_3',
        stage: 'IN_TRANSIT',
        title: 'In Transit to Local Hub',
        location: 'Manhattan West Distribution, NY',
        description: 'Priority courier linehaul arrived at sorting facility',
        timestamp: now - 7_200_000,
        isCompleted: true
      },
      {
        id: 'ev_4',
        stage: 'OUT_FOR_DELIVERY',
        title: 'Out for Delivery',
        location: 'SoHo Courier Fleet',
        description: 'Courier en route with live GPS telemetry',
        timestamp: now,
        isCompleted: false
      },
      {
        id: 'ev_5',
        stage: 'DELIVERED',
        title: 'Delivered',
        location: '418 Mercer St, Apt 6B',
        description: 'Signed at concierge desk',
        timestamp: now,
        isCompleted: false
      }
    ]
  },
  {
    orderNumber: 'VRV-88509',
    userId: 'user_demo_01',
    tenantId: 'tenant_verve_flagship',
    totalAmount: 429,
    subtotal: 429,
    shippingFee: 0,
    discountAmount: 0,
    status: 'PLACED',
    approvalStatus: 'PENDING_APPROVAL',
    approvedByAdminId: null,
    refundReason: null,
    refundedAt: null,
    paymentMethod: 'MOBILE_MONEY',
    paymentBrand: 'MTN MoMo',
    paymentLast4: '8819',
    trackingCode: '1Z999MM20941283',
    carrier: 'Verve Priority Air',
    estimatedDelivery: 'Pending Admin Approval',
    shippingAddress: '418 Mercer St, Apt 6B, New York, NY 10013',
    stripePaymentIntentId: 'momo_seed_88509',
    itemsSummary: 'Chrono S4 Titanium (Brushed Slate)',
    createdAt: now - 1_800_000,
    updatedAt: now - 1_800_000,
    timeline: [
      {
        id: 'ev_m1',
        stage: 'PLACED',
        title: 'Mobile Money Authorized',
        location: 'MTN MoMo Gateway',
        description: 'Awaiting platform admin settlement approval',
        timestamp: now - 1_800_000,
        isCompleted: true
      },
      {
        id: 'ev_m2',
        stage: 'PACKED',
        title: 'Fulfillment Packing',
        location: 'Newark Automated Depot, NJ',
        description: 'Unlocks once admin approves transaction',
        timestamp: now,
        isCompleted: false
      },
      {
        id: 'ev_m3',
        stage: 'IN_TRANSIT',
        title: 'In Transit',
        location: 'Regional Sorting Facility',
        description: 'Awaiting carrier scan',
        timestamp: now,
        isCompleted: false
      },
      {
        id: 'ev_m4',
        stage: 'OUT_FOR_DELIVERY',
        title: 'Out for Delivery',
        location: 'Local Courier Fleet',
        description: 'Courier dispatch pending',
        timestamp: now,
        isCompleted: false
      },
      {
        id: 'ev_m5',
        stage: 'DELIVERED',
        title: 'Delivered',
        location: '418 Mercer St, Apt 6B',
        description: 'Delivery confirmation pending',
        timestamp: now,
        isCompleted: false
      }
    ]
  }
];

export const INITIAL_MESSAGES: SupportMessage[] = [
  {
    id: 'msg_1',
    orderNumber: 'VRV-88412',
    sender: 'AGENT',
    message:
      "Hi Alex! I'm Maya from Verve Concierge. Your shipment VRV-88412 is on schedule in Manhattan. Ask me anything about delivery or returns!",
    timestamp: now - 3_600_000
  }
];

export const INITIAL_AUDIT_LOGS: AuditLog[] = [
  {
    id: 'aud_1',
    actorUserId: 'user_admin_01',
    action: 'TRANSACTION_APPROVED',
    targetId: 'VRV-88412',
    details: 'Approved Visa payment of $564.00',
    createdAt: now - 70_000_000
  },
  {
    id: 'aud_2',
    actorUserId: 'user_merchant_01',
    action: 'LEGAL_CONSENT_ACCEPTED',
    targetId: 'merchant@verve.shop',
    details: 'Accepted Privacy v2026.1 & Terms v2026.1',
    createdAt: now - 86_400_000 * 14
  }
];

export const INITIAL_EMAILS: EmailDispatchRecord[] = [
  {
    id: 'eml_seed_order_1',
    recipientEmail: 'alex.morgan@verve.shop',
    eventType: 'ORDER_CONFIRMATION',
    subject: 'Order Confirmed: VRV-88412',
    previewText: 'Your payment has been authorized via Visa •••• 4242 and dispatched to Verve Priority Air.',
    headline: 'Order VRV-88412 Confirmed',
    greeting: 'Thank you, Alex Morgan!',
    summary: 'Your payment was authorized via Visa •••• 4242 and your shipment is currently in transit to Manhattan.',
    highlightLabel: 'TRACKING REFERENCE',
    highlightValue: '1Z999AA1019482716',
    metaRows: [
      { label: 'Order Number', value: 'VRV-88412' },
      { label: 'Items', value: 'Aura Studio ANC (Obsidian) • Aero Knit Runner (US 10)' },
      { label: 'Total Charged', value: '$564.00' }
    ],
    bodyPlain: '[VERVE] Order Confirmed: VRV-88412\nTracking: 1Z999AA1019482716',
    bodyHtml: '<p>Order VRV-88412 Confirmed</p>',
    orderNumber: 'VRV-88412',
    deliveryStatus: 'SENT',
    isRead: true,
    createdAt: now - 86_400_000
  }
];

export const INITIAL_SECURITY_EVENTS: SecurityEvent[] = [
  {
    id: 'sec_seed_1',
    userId: 'user_demo_01',
    email: 'alex.morgan@verve.shop',
    eventType: 'OWNERSHIP_VERIFIED',
    severity: 'LOW',
    riskScore: 4,
    description: 'Primary account ownership verified with 2FA challenge.',
    deviceFingerprint: 'trusted-initial-session',
    resolved: true,
    createdAt: now - 86_400_000 * 7
  }
];
