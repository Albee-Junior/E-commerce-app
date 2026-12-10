export type ThemeMode = 'dark' | 'light';
export type UserRole = 'CUSTOMER' | 'MERCHANT' | 'ADMIN';
export type SubscriptionTier = 'STARTER' | 'PRO' | 'ENTERPRISE';
export type TenantStatus = 'ACTIVE' | 'SUSPENDED';
export type ApprovalStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REFUNDED';
export type PaymentMethodType = 'STRIPE_CARD' | 'MOBILE_MONEY';
export type CurrencyCode = 'USD' | 'GHS' | 'EUR' | 'GBP';

export type MobileMoneyProvider = 'MTN_MOMO' | 'TELECEL_CASH' | 'AIRTELTIGO' | 'MPESA';

export type CatalogSort = 'RECOMMENDED' | 'PRICE_ASC' | 'PRICE_DESC' | 'TOP_RATED';
export type PriceRangeFilter = 'ALL' | 'UNDER_150' | 'MID_150_350' | 'LUXURY_350_PLUS';

export type EmailEventType =
  | 'SIGNUP'
  | 'SIGNIN'
  | 'OTP'
  | 'ORDER_CONFIRMATION'
  | 'ORDER_ARRIVAL'
  | 'FRAUD_ALERT';

export type SecuritySeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type OtpPurpose =
  | 'ACCOUNT_OWNERSHIP'
  | 'GOOGLE_OWNERSHIP'
  | 'PASSWORD_RESET'
  | 'SUSPICIOUS_LOGIN';

export type RouteId =
  | 'home'
  | 'explore'
  | 'product'
  | 'bag'
  | 'checkout'
  | 'orders'
  | 'wishlist'
  | 'profile'
  | 'settings'
  | 'legal'
  | 'merchant'
  | 'admin'
  | 'security-inbox'
  | 'otp-verify'
  | 'login'
  | 'signup'
  | 'forgot-password'
  | 'reset-password';

export interface User {
  id: string;
  fullName: string;
  email: string;
  passwordHash: string;
  role: UserRole;
  tenantId: string | null;
  tier: string;
  loyaltyPoints: number;
  acceptedTermsVersion: string;
  acceptedPrivacyVersion: string;
  consentAcceptedAt: number;
  marketingOptIn: boolean;
  savedAddress: string;
  savedCityZip: string;
  phone: string;
  defaultCardLast4: string;
  defaultCardBrand: string;
  authProvider: 'PASSWORD' | 'GOOGLE';
  googleSubjectId: string | null;
  emailVerified: boolean;
  ownershipVerified: boolean;
  trustedDeviceFingerprint: string;
  failedLoginAttempts: number;
  lockedUntil: number | null;
  fraudRiskScore: number;
  accountLocked: boolean;
}

export interface EmailDispatchRecord {
  id: string;
  recipientEmail: string;
  eventType: EmailEventType;
  subject: string;
  previewText: string;
  headline: string;
  greeting: string;
  summary: string;
  highlightLabel?: string;
  highlightValue?: string;
  metaRows: { label: string; value: string }[];
  bodyPlain: string;
  bodyHtml: string;
  orderNumber?: string;
  deliveryStatus: 'SENT' | 'BLOCKED' | 'QUEUED';
  isRead: boolean;
  createdAt: number;
}

export interface SecurityEvent {
  id: string;
  userId: string | null;
  email: string;
  eventType: string;
  severity: SecuritySeverity;
  riskScore: number;
  description: string;
  deviceFingerprint: string;
  resolved: boolean;
  createdAt: number;
}

export interface OtpChallenge {
  id: string;
  email: string;
  purpose: OtpPurpose;
  salt: string;
  codeHash: string;
  expiresAt: number;
  attempts: number;
  verified: boolean;
  createdAt: number;
}

export interface Tenant {
  id: string;
  ownerUserId: string;
  storeName: string;
  slug: string;
  subscriptionTier: SubscriptionTier;
  maxSkuSlots: number;
  maxUnitCapacity: number;
  monthlyFeeUsd: number;
  status: TenantStatus;
}

export interface Product {
  id: string;
  tenantId: string;
  name: string;
  brand: string;
  category: string;
  price: number;
  originalPrice: number | null;
  rating: number;
  reviewCount: number;
  stockCount: number;
  description: string;
  highlights: string[];
  colors: string[];
  sizes: string[];
  imageUrl: string;
  accentHex: string;
  isFeatured: boolean;
  tags: string[];
}

export interface CartItem {
  id: string;
  productId: string;
  selectedColor: string;
  selectedSize: string;
  quantity: number;
}

export interface CartLineItem {
  cartItem: CartItem;
  product: Product;
  lineTotal: number;
}

export interface OrderTimelineEvent {
  id: string;
  stage: string;
  title: string;
  location: string;
  description: string;
  timestamp: number;
  isCompleted: boolean;
}

export interface SupportMessage {
  id: string;
  orderNumber: string;
  sender: 'USER' | 'AGENT' | 'SYSTEM';
  message: string;
  timestamp: number;
}

export interface Order {
  orderNumber: string;
  userId: string;
  tenantId: string;
  totalAmount: number;
  subtotal: number;
  shippingFee: number;
  discountAmount: number;
  status: string;
  approvalStatus: ApprovalStatus;
  approvedByAdminId: string | null;
  refundReason: string | null;
  refundedAt: number | null;
  paymentMethod: PaymentMethodType;
  paymentBrand: string;
  paymentLast4: string;
  trackingCode: string;
  carrier: string;
  estimatedDelivery: string;
  shippingAddress: string;
  stripePaymentIntentId: string;
  itemsSummary: string;
  createdAt: number;
  updatedAt: number;
  timeline: OrderTimelineEvent[];
}

export interface ProductReview {
  id: string;
  productId: string;
  authorName: string;
  rating: number;
  comment: string;
  createdAt: number;
}

export interface UserActivity {
  id: string;
  productId: string;
  category: string;
  actionType: 'VIEW' | 'FAVORITE' | 'CART' | 'PURCHASE';
  weight: number;
  timestamp: number;
}

export interface AuditLog {
  id: string;
  actorUserId: string;
  action: string;
  targetId: string;
  details: string;
  createdAt: number;
}

export interface UserSettings {
  theme: ThemeMode;
  pushShipmentsEnabled: boolean;
  priceDropAlertsEnabled: boolean;
  biometricCheckoutEnabled: boolean;
  personalizedRecommendationsEnabled: boolean;
  currency: CurrencyCode;
  backendBaseUrl: string;
  loggedInUserId: string | null;
}

export interface StoragePlanSpec {
  tierCode: SubscriptionTier;
  title: string;
  maxSkus: number;
  maxUnits: number;
  monthlyFeeUsd: number;
  description: string;
}

export interface RecommendedProduct {
  product: Product;
  matchScore: number;
  reason: string;
}
