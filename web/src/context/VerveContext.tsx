import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import {
  AuditLog,
  CartItem,
  CartLineItem,
  CatalogSort,
  CurrencyCode,
  EmailDispatchRecord,
  MobileMoneyProvider,
  Order,
  OtpChallenge,
  OtpPurpose,
  PaymentMethodType,
  PriceRangeFilter,
  Product,
  ProductReview,
  RecommendedProduct,
  RouteId,
  SecurityEvent,
  SubscriptionTier,
  SupportMessage,
  Tenant,
  TenantStatus,
  ThemeMode,
  User,
  UserActivity,
  UserSettings
} from '../types';
import {
  INITIAL_AUDIT_LOGS,
  INITIAL_EMAILS,
  INITIAL_MESSAGES,
  INITIAL_ORDERS,
  INITIAL_PRODUCTS,
  INITIAL_REVIEWS,
  INITIAL_SECURITY_EVENTS,
  INITIAL_TENANTS,
  INITIAL_USERS,
  LEGAL_POLICIES,
  STORAGE_PLANS
} from '../data/seedData';
import {
  calculateOrderTotals,
  detectCardBrand,
  isValidLuhn,
  rankPersonalized,
  validateMobileMoney
} from '../lib/commerceEngine';
import {
  createOtpChallenge,
  evaluateCheckoutFraud,
  evaluateLoginFraud,
  getBrowserDeviceFingerprint,
  hashPasswordWithSalt,
  LOCKOUT_DURATION_MS,
  MAX_FAILED_AUTH_ATTEMPTS,
  randomHex,
  verifyOtpChallenge,
  verifyPasswordHash
} from '../lib/securityEngine';
import {
  buildFraudAlertEmail,
  buildOrderArrivalEmail,
  buildOrderConfirmationEmail,
  buildOtpEmail,
  buildSigninEmail,
  buildSignupEmail
} from '../lib/emailTemplates';

const STORAGE_KEY = 'verve_web_state_v2';
const LEGACY_STORAGE_KEY = 'verve_web_state_v1';

interface PersistedState {
  users: User[];
  tenants: Tenant[];
  products: Product[];
  cart: CartItem[];
  orders: Order[];
  messages: SupportMessage[];
  reviews: ProductReview[];
  wishlistIds: string[];
  activities: UserActivity[];
  auditLogs: AuditLog[];
  emails: EmailDispatchRecord[];
  securityEvents: SecurityEvent[];
  otpChallenges: OtpChallenge[];
  settings: UserSettings;
}

const DEFAULT_SETTINGS: UserSettings = {
  theme: 'dark',
  pushShipmentsEnabled: true,
  priceDropAlertsEnabled: true,
  biometricCheckoutEnabled: false,
  personalizedRecommendationsEnabled: true,
  currency: 'USD',
  backendBaseUrl: 'http://localhost:4000',
  loggedInUserId: 'user_demo_01'
};

type LegacyRawUser = Partial<User> & { password?: string };

function normalizeUserRecord(raw: LegacyRawUser): User {
  const passwordHash =
    raw.passwordHash && raw.passwordHash.startsWith('vsha256$')
      ? raw.passwordHash
      : hashPasswordWithSalt(raw.password || randomHex(12));
  return {
    id: raw.id || `usr_${randomHex(4)}`,
    fullName: raw.fullName || 'Verve Member',
    email: (raw.email || '').toLowerCase(),
    passwordHash,
    role: raw.role || 'CUSTOMER',
    tenantId: raw.tenantId ?? null,
    tier: raw.tier || 'VERVE MEMBER',
    loyaltyPoints: raw.loyaltyPoints ?? 250,
    acceptedTermsVersion: raw.acceptedTermsVersion || LEGAL_POLICIES.termsVersion,
    acceptedPrivacyVersion: raw.acceptedPrivacyVersion || LEGAL_POLICIES.privacyVersion,
    consentAcceptedAt: raw.consentAcceptedAt ?? Date.now(),
    marketingOptIn: Boolean(raw.marketingOptIn),
    savedAddress: raw.savedAddress || '418 Mercer St, Apt 6B',
    savedCityZip: raw.savedCityZip || 'New York, NY 10013',
    phone: raw.phone || '+1 (212) 555-0199',
    defaultCardLast4: raw.defaultCardLast4 || '4242',
    defaultCardBrand: raw.defaultCardBrand || 'Visa',
    authProvider: raw.authProvider || 'PASSWORD',
    googleSubjectId: raw.googleSubjectId ?? null,
    emailVerified: raw.emailVerified ?? true,
    ownershipVerified: raw.ownershipVerified ?? true,
    trustedDeviceFingerprint: raw.trustedDeviceFingerprint || '',
    failedLoginAttempts: raw.failedLoginAttempts ?? 0,
    lockedUntil: raw.lockedUntil ?? null,
    fraudRiskScore: raw.fraudRiskScore ?? 0,
    accountLocked: Boolean(raw.accountLocked)
  };
}

function loadInitialState(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY) ?? localStorage.getItem(LEGACY_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedState> & { users?: LegacyRawUser[] };
      if (parsed && Array.isArray(parsed.products) && Array.isArray(parsed.users)) {
        if (localStorage.getItem(LEGACY_STORAGE_KEY)) {
          localStorage.removeItem(LEGACY_STORAGE_KEY);
        }
        return {
          users: parsed.users.map(normalizeUserRecord),
          tenants: parsed.tenants ?? INITIAL_TENANTS,
          products: parsed.products,
          cart: parsed.cart ?? [],
          orders: parsed.orders ?? INITIAL_ORDERS,
          messages: parsed.messages ?? INITIAL_MESSAGES,
          reviews: parsed.reviews ?? INITIAL_REVIEWS,
          wishlistIds: parsed.wishlistIds ?? [],
          activities: parsed.activities ?? [],
          auditLogs: parsed.auditLogs ?? INITIAL_AUDIT_LOGS,
          emails: parsed.emails ?? INITIAL_EMAILS,
          securityEvents: parsed.securityEvents ?? INITIAL_SECURITY_EVENTS,
          otpChallenges: parsed.otpChallenges ?? [],
          settings: { ...DEFAULT_SETTINGS, ...parsed.settings }
        };
      }
    }
  } catch {
    // Fallback to default seed state
  }
  return {
    users: INITIAL_USERS,
    tenants: INITIAL_TENANTS,
    products: INITIAL_PRODUCTS,
    cart: [],
    orders: INITIAL_ORDERS,
    messages: INITIAL_MESSAGES,
    reviews: INITIAL_REVIEWS,
    wishlistIds: [],
    activities: [],
    auditLogs: INITIAL_AUDIT_LOGS,
    emails: INITIAL_EMAILS,
    securityEvents: INITIAL_SECURITY_EVENTS,
    otpChallenges: [],
    settings: DEFAULT_SETTINGS
  };
}

interface VerveContextValue {
  route: RouteId;
  routeParam: string | null;
  navigate: (route: RouteId, param?: string | null) => void;
  goBack: () => void;
  settings: UserSettings;
  currentUser: User | null;
  currentTenant: Tenant | null;
  users: User[];
  tenants: Tenant[];
  products: Product[];
  cartLines: CartLineItem[];
  cartCount: number;
  orders: Order[];
  messages: SupportMessage[];
  reviews: ProductReview[];
  wishlistIds: string[];
  recommendations: RecommendedProduct[];
  recentlyViewedProducts: Product[];
  auditLogs: AuditLog[];
  emails: EmailDispatchRecord[];
  unreadEmailCount: number;
  securityEvents: SecurityEvent[];
  pendingOtpChallenge: { email: string; purpose: OtpPurpose; demoCode?: string } | null;
  deviceFingerprint: string;

  // Filter / Promo state
  searchQuery: string;
  setSearchQuery: (q: string) => void;
  selectedCategory: string;
  setSelectedCategory: (cat: string) => void;
  selectedTenantFilter: string;
  setSelectedTenantFilter: (tenantId: string) => void;
  selectedPriceRange: PriceRangeFilter;
  setSelectedPriceRange: (range: PriceRangeFilter) => void;
  sortOption: CatalogSort;
  setSortOption: (sort: CatalogSort) => void;
  appliedPromoCode: string;
  applyPromoCode: (code: string) => { ok: boolean; message: string };
  clearPromo: () => void;

  // Notifications
  toastMessage: string | null;
  clearToast: () => void;
  showToast: (msg: string) => void;

  // Theme & Settings
  toggleTheme: () => void;
  setTheme: (mode: ThemeMode) => void;
  setCurrency: (code: CurrencyCode) => void;
  updateSetting: <K extends keyof UserSettings>(key: K, value: UserSettings[K]) => void;

  // Auth, Google Ownership, OTP, Fraud & Legal
  login: (email: string, password: string) => { ok: boolean; requiresOtp?: boolean; error?: string };
  demoLogin: (email: string) => void;
  signUp: (input: {
    fullName: string;
    email: string;
    password: string;
    registerAsMerchant: boolean;
    storeName: string;
    acceptedLegal: boolean;
    marketingOptIn: boolean;
  }) => { ok: boolean; requiresOtp?: boolean; error?: string };
  authenticateWithGoogle: (input: {
    email: string;
    fullName: string;
    googleSubjectId: string;
    emailVerified: boolean;
    registerAsMerchant?: boolean;
    storeName?: string;
    acceptedLegal?: boolean;
    marketingOptIn?: boolean;
  }) => { ok: boolean; requiresOtp?: boolean; requiresConsent?: boolean; error?: string };
  requestOwnershipOtp: (email: string, purpose?: OtpPurpose) => { ok: boolean; message: string };
  verifyOwnershipOtp: (email: string, code: string) => { ok: boolean; error?: string };
  signOut: () => void;
  requestPasswordReset: (email: string) => { ok: boolean; demoCode?: string; message: string };
  resetPassword: (email: string, code: string, newPassword: string) => { ok: boolean; error?: string };
  acceptLegalConsent: (marketingOptIn: boolean) => void;
  updateAddress: (address: string, cityZip: string, phone: string) => void;
  markEmailRead: (emailId: string) => void;
  resolveSecurityEvent: (eventId: string) => void;
  lockAccountEmergency: () => void;
  adminUnlockAccount: (userId: string) => { ok: boolean; error?: string };

  // Shopping & Checkout
  openProduct: (productId: string) => void;
  toggleWishlist: (productId: string) => void;
  addToCart: (product: Product, color: string, size: string, qty?: number) => void;
  updateCartQty: (cartItemId: string, qty: number) => void;
  removeCartItem: (cartItemId: string) => void;
  saveCartForLater: (line: CartLineItem) => void;
  submitReview: (productId: string, rating: number, comment: string) => void;
  placeOrder: (input: {
    shippingAddress: string;
    deliverySpeed: string;
    paymentMethod: PaymentMethodType;
    cardHolder: string;
    cardNumber: string;
    cardExpiry: string;
    cardCvc: string;
    useSavedCard: boolean;
    momoProvider: MobileMoneyProvider;
    momoPhone: string;
    momoPin: string;
  }) => { ok: boolean; order?: Order; error?: string };
  reorderOrder: (order: Order) => void;
  advanceShipmentStage: (orderNumber: string) => string | null;
  sendSupportMessage: (orderNumber: string, text: string) => void;

  // Multi-Tenant Merchant Actions
  launchMerchantStore: (storeName: string) => { ok: boolean; error?: string };
  addMerchantProduct: (input: {
    tenantId: string;
    name: string;
    category: string;
    price: number;
    stockCount: number;
    description: string;
  }) => { ok: boolean; error?: string };
  restockProduct: (tenantId: string, productId: string, delta: number) => { ok: boolean; error?: string };
  subscribeStoragePlan: (input: {
    tenantId: string;
    plan: SubscriptionTier;
    paymentMethod: PaymentMethodType;
    momoPhone?: string;
    momoPin?: string;
  }) => { ok: boolean; error?: string };

  // Platform Admin Actions
  approveTransaction: (orderNumber: string) => { ok: boolean; error?: string };
  refundTransaction: (orderNumber: string, reason: string) => { ok: boolean; error?: string };
  setTenantStatus: (tenantId: string, status: TenantStatus) => { ok: boolean; error?: string };
}

const VerveContext = createContext<VerveContextValue | null>(null);

export const VerveProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [state, setState] = useState<PersistedState>(loadInitialState);
  const [history, setHistory] = useState<{ route: RouteId; param: string | null }[]>([
    { route: 'home', param: null }
  ]);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [selectedTenantFilter, setSelectedTenantFilter] = useState('ALL');
  const [selectedPriceRange, setSelectedPriceRange] = useState<PriceRangeFilter>('ALL');
  const [sortOption, setSortOption] = useState<CatalogSort>('RECOMMENDED');
  const [appliedPromoCode, setAppliedPromoCode] = useState('');
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [pendingOtpChallenge, setPendingOtpChallenge] = useState<{
    email: string;
    purpose: OtpPurpose;
    demoCode?: string;
  } | null>(null);
  const deviceFingerprint = useMemo(() => getBrowserDeviceFingerprint(), []);

  const currentEntry = history[history.length - 1];
  const route = currentEntry.route;
  const routeParam = currentEntry.param;

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Ignore quota errors
    }
  }, [state]);

  useEffect(() => {
    const root = document.documentElement;
    if (state.settings.theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
  }, [state.settings.theme]);

  useEffect(() => {
    if (!toastMessage) return;
    const t = setTimeout(() => setToastMessage(null), 3400);
    return () => clearTimeout(t);
  }, [toastMessage]);

  const navigate = (nextRoute: RouteId, param: string | null = null) => {
    setHistory((prev) => {
      const top = prev[prev.length - 1];
      if (top.route === nextRoute && top.param === param) return prev;
      return [...prev.slice(-20), { route: nextRoute, param }];
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const goBack = () => {
    setHistory((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));
  };

  const showToast = (msg: string) => setToastMessage(msg);
  const clearToast = () => setToastMessage(null);

  const currentUser = useMemo(
    () => state.users.find((u) => u.id === state.settings.loggedInUserId) ?? null,
    [state.users, state.settings.loggedInUserId]
  );

  const currentTenant = useMemo(
    () => (currentUser?.tenantId ? state.tenants.find((t) => t.id === currentUser.tenantId) ?? null : null),
    [state.tenants, currentUser]
  );

  const cartLines = useMemo<CartLineItem[]>(() => {
    const pMap = new Map(state.products.map((p) => [p.id, p]));
    return state.cart
      .map((item) => {
        const product = pMap.get(item.productId);
        if (!product) return null;
        return { cartItem: item, product, lineTotal: product.price * item.quantity };
      })
      .filter((x): x is CartLineItem => x !== null);
  }, [state.cart, state.products]);

  const cartCount = useMemo(
    () => cartLines.reduce((sum, l) => sum + l.cartItem.quantity, 0),
    [cartLines]
  );

  const recommendations = useMemo(
    () =>
      rankPersonalized(
        state.products,
        state.activities,
        new Set(state.cart.map((c) => c.productId)),
        state.settings.personalizedRecommendationsEnabled
      ),
    [state.products, state.activities, state.cart, state.settings.personalizedRecommendationsEnabled]
  );

  const recentlyViewedProducts = useMemo(() => {
    const pMap = new Map(state.products.map((p) => [p.id, p]));
    const seen = new Set<string>();
    const list: Product[] = [];
    for (const act of state.activities) {
      if (act.actionType === 'VIEW' && !seen.has(act.productId)) {
        const prod = pMap.get(act.productId);
        if (prod) {
          seen.add(prod.id);
          list.push(prod);
        }
      }
      if (list.length >= 6) break;
    }
    return list;
  }, [state.activities, state.products]);

  const toggleTheme = () => {
    setState((prev) => ({
      ...prev,
      settings: { ...prev.settings, theme: prev.settings.theme === 'dark' ? 'light' : 'dark' }
    }));
  };

  const setTheme = (mode: ThemeMode) => {
    setState((prev) => ({ ...prev, settings: { ...prev.settings, theme: mode } }));
  };

  const setCurrency = (currency: CurrencyCode) => {
    setState((prev) => ({ ...prev, settings: { ...prev.settings, currency } }));
  };

  const updateSetting = <K extends keyof UserSettings>(key: K, value: UserSettings[K]) => {
    setState((prev) => ({ ...prev, settings: { ...prev.settings, [key]: value } }));
  };

  const applyPromoCode = (rawCode: string): { ok: boolean; message: string } => {
    const upper = rawCode.trim().toUpperCase();
    if (upper === 'VERVE15') {
      setAppliedPromoCode('VERVE15');
      return { ok: true, message: 'VERVE15 applied (15% off)' };
    }
    if (upper === 'WELCOME10') {
      setAppliedPromoCode('WELCOME10');
      return { ok: true, message: 'WELCOME10 applied (10% off)' };
    }
    if (upper === 'LOYAL10') {
      if ((currentUser?.loyaltyPoints ?? 0) < 500) {
        return { ok: false, message: 'Need 500 loyalty points to redeem LOYAL10' };
      }
      setAppliedPromoCode('LOYAL10');
      return { ok: true, message: 'LOYAL10 applied (500 pts redeemed for $10 off)' };
    }
    return { ok: false, message: 'Unknown promo code. Try VERVE15, WELCOME10, or LOYAL10' };
  };

  const clearPromo = () => setAppliedPromoCode('');

  const unreadEmailCount = useMemo(
    () =>
      state.emails.filter(
        (e) =>
          !e.isRead &&
          (!currentUser ||
            currentUser.role === 'ADMIN' ||
            e.recipientEmail.toLowerCase() === currentUser.email.toLowerCase())
      ).length,
    [state.emails, currentUser]
  );

  const login = (email: string, password: string): { ok: boolean; requiresOtp?: boolean; error?: string } => {
    const clean = email.trim().toLowerCase();
    const user = state.users.find((u) => u.email.toLowerCase() === clean);
    if (!user) return { ok: false, error: `No Verve account found for ${clean}` };

    const nowTs = Date.now();
    if (user.accountLocked || (user.lockedUntil && user.lockedUntil > nowTs)) {
      return {
        ok: false,
        error: 'Account temporarily locked by Fraud Shield due to suspicious activity. Check Security Inbox or contact Admin.'
      };
    }

    const credentialsValid = verifyPasswordHash(password, user.passwordHash);
    const assessment = evaluateLoginFraud(user, deviceFingerprint, credentialsValid, nowTs);

    if (!credentialsValid) {
      const nextAttempts = user.failedLoginAttempts + 1;
      const lockedUntil = assessment.shouldLockAccount ? nowTs + LOCKOUT_DURATION_MS : user.lockedUntil;
      const secEv: SecurityEvent = {
        id: `sec_${nowTs}_${randomHex(3)}`,
        userId: user.id,
        email: clean,
        eventType: assessment.shouldLockAccount ? 'BRUTE_FORCE_LOCKOUT' : 'FAILED_LOGIN_ATTEMPT',
        severity: assessment.severity,
        riskScore: assessment.riskScore,
        description: assessment.reasons.join(' • '),
        deviceFingerprint,
        resolved: false,
        createdAt: nowTs
      };
      const fraudMail = assessment.shouldLockAccount
        ? buildFraudAlertEmail({
            email: user.email,
            fullName: user.fullName,
            reason: `5 consecutive failed sign-in attempts detected from device ${deviceFingerprint}. Account locked for 15 minutes.`,
            riskScore: assessment.riskScore,
            deviceFingerprint,
            accountLocked: true
          })
        : null;

      setState((prev) => ({
        ...prev,
        users: prev.users.map((u) =>
          u.id === user.id
            ? {
                ...u,
                failedLoginAttempts: nextAttempts,
                lockedUntil,
                accountLocked: assessment.shouldLockAccount ? true : u.accountLocked,
                fraudRiskScore: assessment.riskScore
              }
            : u
        ),
        securityEvents: [secEv, ...prev.securityEvents],
        emails: fraudMail ? [fraudMail, ...prev.emails] : prev.emails
      }));

      return {
        ok: false,
        error: assessment.shouldLockAccount
          ? 'Too many failed attempts. Account locked for 15 minutes and Fraud Alert email dispatched.'
          : `Incorrect password (${nextAttempts}/${MAX_FAILED_AUTH_ATTEMPTS} attempts before lock).`
      };
    }

    const unrecognizedDevice =
      Boolean(user.trustedDeviceFingerprint) && user.trustedDeviceFingerprint !== deviceFingerprint;
    const needsOtp = assessment.requiresOtpChallenge;
    const signinMail = buildSigninEmail({
      email: user.email,
      fullName: user.fullName,
      method: user.authProvider,
      deviceFingerprint,
      recognizedDevice: !unrecognizedDevice
    });

    const newEmails: EmailDispatchRecord[] = [signinMail];
    const newChallenges: OtpChallenge[] = [...state.otpChallenges];
    const newSecEvents: SecurityEvent[] = [];

    if (needsOtp) {
      const purpose: OtpPurpose = unrecognizedDevice ? 'SUSPICIOUS_LOGIN' : 'ACCOUNT_OWNERSHIP';
      const { code, challenge } = createOtpChallenge(user.email, purpose, nowTs);
      newChallenges.unshift(challenge);
      newEmails.unshift(
        buildOtpEmail({
          email: user.email,
          fullName: user.fullName,
          otpCode: code,
          purpose: unrecognizedDevice ? 'New Device Ownership Check' : 'Account Ownership Verification'
        })
      );
      setPendingOtpChallenge({ email: user.email, purpose, demoCode: code });
      if (unrecognizedDevice) {
        newSecEvents.push({
          id: `sec_${nowTs}_${randomHex(3)}`,
          userId: user.id,
          email: user.email,
          eventType: 'UNRECOGNIZED_DEVICE_LOGIN',
          severity: 'MEDIUM',
          riskScore: assessment.riskScore,
          description: `Sign-in from new device ${deviceFingerprint}; OTP ownership check issued.`,
          deviceFingerprint,
          resolved: false,
          createdAt: nowTs
        });
      }
    }

    setState((prev) => ({
      ...prev,
      users: prev.users.map((u) =>
        u.id === user.id
          ? {
              ...u,
              failedLoginAttempts: 0,
              lockedUntil: null,
              trustedDeviceFingerprint: u.trustedDeviceFingerprint || deviceFingerprint
            }
          : u
      ),
      emails: [...newEmails, ...prev.emails],
      otpChallenges: newChallenges,
      securityEvents: [...newSecEvents, ...prev.securityEvents],
      settings: { ...prev.settings, loggedInUserId: user.id }
    }));

    showToast(needsOtp ? 'Sign-in verified — complete 6-digit OTP ownership check' : `Signed in as ${user.fullName}`);
    return { ok: true, requiresOtp: needsOtp };
  };

  const demoLogin = (email: string) => {
    const user = state.users.find((u) => u.email.toLowerCase() === email.toLowerCase());
    if (!user) return;
    setState((prev) => ({ ...prev, settings: { ...prev.settings, loggedInUserId: user.id } }));
    showToast(`Switched to ${user.role}: ${user.fullName}`);
    navigate('profile');
  };

  const signUp = (input: {
    fullName: string;
    email: string;
    password: string;
    registerAsMerchant: boolean;
    storeName: string;
    acceptedLegal: boolean;
    marketingOptIn: boolean;
  }): { ok: boolean; requiresOtp?: boolean; error?: string } => {
    if (!input.acceptedLegal) {
      return { ok: false, error: 'You must accept the Privacy Policy and Terms of Service to register' };
    }
    const cleanName = input.fullName.trim();
    const cleanEmail = input.email.trim().toLowerCase();
    const cleanStore = input.storeName.trim();
    if (cleanName.length < 2) return { ok: false, error: 'Enter your full name' };
    if (!cleanEmail.includes('@') || !cleanEmail.includes('.')) {
      return { ok: false, error: 'Enter a valid email address' };
    }
    if (input.password.length < 8) {
      return { ok: false, error: 'Password must be at least 8 characters for account hardening' };
    }
    if (input.registerAsMerchant && cleanStore.length < 3) {
      return { ok: false, error: 'Enter a store name (at least 3 characters)' };
    }
    if (state.users.some((u) => u.email.toLowerCase() === cleanEmail)) {
      return { ok: false, error: 'An account already exists with this email' };
    }

    const nowTs = Date.now();
    const userId = `usr_${randomHex(5)}`;
    let tenantId: string | null = null;
    let newTenant: Tenant | null = null;
    let starterProducts: Product[] = [];

    if (input.registerAsMerchant) {
      tenantId = `tenant_${randomHex(5)}`;
      const slug = cleanStore.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'store';
      newTenant = {
        id: tenantId,
        ownerUserId: userId,
        storeName: cleanStore,
        slug: `${slug}-${randomHex(2)}`,
        subscriptionTier: 'STARTER',
        maxSkuSlots: 5,
        maxUnitCapacity: 50,
        monthlyFeeUsd: 0,
        status: 'ACTIVE'
      };
      starterProducts = [
        {
          id: `prod_${randomHex(4)}`,
          tenantId,
          name: `${cleanStore} Desk Hub`,
          brand: cleanStore,
          category: 'Home Tech',
          price: 129,
          originalPrice: 155,
          rating: 4.8,
          reviewCount: 4,
          stockCount: 10,
          description: `Starter storefront SKU launched by ${cleanStore}. Precision anodized desktop organizer.`,
          highlights: ['Starter Inventory', 'Anodized Alloy', 'USB-C Passthrough'],
          colors: ['Obsidian', 'Silver'],
          sizes: ['One Size'],
          imageUrl: '/images/img_hero_editorial.jpg',
          accentHex: '#4F7BFF',
          isFeatured: false,
          tags: ['home', 'starter', slug]
        },
        {
          id: `prod_${randomHex(4)}`,
          tenantId,
          name: `${cleanStore} Studio Audio`,
          brand: cleanStore,
          category: 'Audio',
          price: 165,
          originalPrice: null,
          rating: 4.9,
          reviewCount: 6,
          stockCount: 8,
          description: `Signature acoustic monitor curated by ${cleanStore} inside Verve Multi-Tenant Marketplace.`,
          highlights: ['Starter Inventory', 'Hi-Res Acoustic', '24h Battery'],
          colors: ['Matte Black'],
          sizes: ['One Size'],
          imageUrl: '/images/img_prod_audio.jpg',
          accentHex: '#2EE6A6',
          isFeatured: false,
          tags: ['audio', 'starter', slug]
        }
      ];
    }

    const { code, challenge } = createOtpChallenge(cleanEmail, 'ACCOUNT_OWNERSHIP', nowTs);
    const welcomeMail = buildSignupEmail({
      email: cleanEmail,
      fullName: cleanName,
      authProvider: 'PASSWORD',
      role: input.registerAsMerchant ? 'MERCHANT' : 'CUSTOMER'
    });
    const otpMail = buildOtpEmail({
      email: cleanEmail,
      fullName: cleanName,
      otpCode: code,
      purpose: 'Account Ownership Verification'
    });

    const newUser: User = {
      id: userId,
      fullName: cleanName,
      email: cleanEmail,
      passwordHash: hashPasswordWithSalt(input.password),
      role: input.registerAsMerchant ? 'MERCHANT' : 'CUSTOMER',
      tenantId,
      tier: input.registerAsMerchant ? 'STARTER STORE' : 'VERVE MEMBER',
      loyaltyPoints: 250,
      acceptedTermsVersion: LEGAL_POLICIES.termsVersion,
      acceptedPrivacyVersion: LEGAL_POLICIES.privacyVersion,
      consentAcceptedAt: nowTs,
      marketingOptIn: input.marketingOptIn,
      savedAddress: '418 Mercer St, Apt 6B',
      savedCityZip: 'New York, NY 10013',
      phone: '+1 (212) 555-0199',
      defaultCardLast4: '4242',
      defaultCardBrand: 'Visa',
      authProvider: 'PASSWORD',
      googleSubjectId: null,
      emailVerified: false,
      ownershipVerified: false,
      trustedDeviceFingerprint: deviceFingerprint,
      failedLoginAttempts: 0,
      lockedUntil: null,
      fraudRiskScore: 5,
      accountLocked: false
    };

    const consentAudit: AuditLog = {
      id: `aud_${nowTs}`,
      actorUserId: userId,
      action: 'LEGAL_CONSENT_ACCEPTED',
      targetId: cleanEmail,
      details: `Accepted Privacy v${LEGAL_POLICIES.privacyVersion} & Terms v${LEGAL_POLICIES.termsVersion}`,
      createdAt: nowTs
    };

    setPendingOtpChallenge({ email: cleanEmail, purpose: 'ACCOUNT_OWNERSHIP', demoCode: code });
    setState((prev) => ({
      ...prev,
      users: [...prev.users, newUser],
      tenants: newTenant ? [...prev.tenants, newTenant] : prev.tenants,
      products: starterProducts.length ? [...starterProducts, ...prev.products] : prev.products,
      auditLogs: [consentAudit, ...prev.auditLogs],
      emails: [otpMail, welcomeMail, ...prev.emails],
      otpChallenges: [challenge, ...prev.otpChallenges],
      settings: { ...prev.settings, loggedInUserId: newUser.id }
    }));
    showToast(`Welcome ${cleanName}! Check your Security Inbox for your 6-digit ownership OTP.`);
    return { ok: true, requiresOtp: true };
  };

  const authenticateWithGoogle = (input: {
    email: string;
    fullName: string;
    googleSubjectId: string;
    emailVerified: boolean;
    registerAsMerchant?: boolean;
    storeName?: string;
    acceptedLegal?: boolean;
    marketingOptIn?: boolean;
  }): { ok: boolean; requiresOtp?: boolean; requiresConsent?: boolean; error?: string } => {
    const cleanEmail = input.email.trim().toLowerCase();
    const cleanName = input.fullName.trim() || 'Google Member';
    const cleanSub = input.googleSubjectId.trim();
    const nowTs = Date.now();

    if (!cleanEmail.includes('@') || !cleanSub) {
      return { ok: false, error: 'Invalid Google identity payload' };
    }

    if (!input.emailVerified) {
      const fraudMail = buildFraudAlertEmail({
        email: cleanEmail,
        fullName: cleanName,
        reason: 'Google sign-in rejected because Google reported email_verified = false for this account.',
        riskScore: 72,
        deviceFingerprint,
        accountLocked: false
      });
      const ev: SecurityEvent = {
        id: `sec_${nowTs}_${randomHex(3)}`,
        userId: null,
        email: cleanEmail,
        eventType: 'UNVERIFIED_GOOGLE_EMAIL',
        severity: 'HIGH',
        riskScore: 72,
        description: `Rejected unverified Google account attempt for ${cleanEmail}`,
        deviceFingerprint,
        resolved: false,
        createdAt: nowTs
      };
      setState((prev) => ({
        ...prev,
        emails: [fraudMail, ...prev.emails],
        securityEvents: [ev, ...prev.securityEvents]
      }));
      return { ok: false, error: 'Google email is unverified. Only verified Google accounts can access Verve.' };
    }

    const existing = state.users.find((u) => u.email.toLowerCase() === cleanEmail);
    if (existing) {
      if (existing.accountLocked || (existing.lockedUntil && existing.lockedUntil > nowTs)) {
        return { ok: false, error: 'Account is currently locked by Fraud Shield.' };
      }
      if (existing.googleSubjectId && existing.googleSubjectId !== cleanSub) {
        const fraudMail = buildFraudAlertEmail({
          email: existing.email,
          fullName: existing.fullName,
          reason: `Account takeover protection triggered: Google Subject ID mismatch (${cleanSub.slice(0, 8)} != registered subject). Account locked.`,
          riskScore: 95,
          deviceFingerprint,
          accountLocked: true
        });
        const ev: SecurityEvent = {
          id: `sec_${nowTs}_${randomHex(3)}`,
          userId: existing.id,
          email: existing.email,
          eventType: 'GOOGLE_SUB_MISMATCH',
          severity: 'CRITICAL',
          riskScore: 95,
          description: 'Google Subject ID mismatch detected during sign-in; account automatically frozen.',
          deviceFingerprint,
          resolved: false,
          createdAt: nowTs
        };
        setState((prev) => ({
          ...prev,
          users: prev.users.map((u) =>
            u.id === existing.id ? { ...u, accountLocked: true, fraudRiskScore: 95 } : u
          ),
          emails: [fraudMail, ...prev.emails],
          securityEvents: [ev, ...prev.securityEvents]
        }));
        return {
          ok: false,
          error: 'Google account ownership mismatch detected! Account frozen and Fraud Alert email sent.'
        };
      }

      const unrecognizedDevice =
        Boolean(existing.trustedDeviceFingerprint) && existing.trustedDeviceFingerprint !== deviceFingerprint;
      const needsOtp = !existing.ownershipVerified || unrecognizedDevice || !existing.googleSubjectId;
      const signinMail = buildSigninEmail({
        email: existing.email,
        fullName: existing.fullName,
        method: 'GOOGLE',
        deviceFingerprint,
        recognizedDevice: !unrecognizedDevice
      });
      const newEmails: EmailDispatchRecord[] = [signinMail];
      const nextChallenges = [...state.otpChallenges];

      if (needsOtp) {
        const { code, challenge } = createOtpChallenge(existing.email, 'GOOGLE_OWNERSHIP', nowTs);
        nextChallenges.unshift(challenge);
        newEmails.unshift(
          buildOtpEmail({
            email: existing.email,
            fullName: existing.fullName,
            otpCode: code,
            purpose: 'Google Account Ownership Confirmation'
          })
        );
        setPendingOtpChallenge({ email: existing.email, purpose: 'GOOGLE_OWNERSHIP', demoCode: code });
      }

      setState((prev) => ({
        ...prev,
        users: prev.users.map((u) =>
          u.id === existing.id
            ? {
                ...u,
                googleSubjectId: u.googleSubjectId || cleanSub,
                authProvider: 'GOOGLE',
                emailVerified: true,
                failedLoginAttempts: 0
              }
            : u
        ),
        emails: [...newEmails, ...prev.emails],
        otpChallenges: nextChallenges,
        settings: { ...prev.settings, loggedInUserId: existing.id }
      }));

      showToast(needsOtp ? 'Google verified — enter 6-digit OTP to confirm account ownership' : `Welcome back, ${existing.fullName}`);
      return { ok: true, requiresOtp: needsOtp };
    }

    // New user via Google Sign-Up requires legal consent
    if (!input.acceptedLegal) {
      return {
        ok: false,
        requiresConsent: true,
        error: 'Accept the Privacy Policy and Terms of Service to complete Google Sign-Up.'
      };
    }

    const userId = `usr_${randomHex(5)}`;
    const wantsMerchant = Boolean(input.registerAsMerchant && input.storeName && input.storeName.trim().length >= 3);
    const cleanStore = input.storeName?.trim() || '';
    let tenantId: string | null = null;
    let newTenant: Tenant | null = null;
    let starterProducts: Product[] = [];

    if (wantsMerchant) {
      tenantId = `tenant_${randomHex(5)}`;
      const slug = cleanStore.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'store';
      newTenant = {
        id: tenantId,
        ownerUserId: userId,
        storeName: cleanStore,
        slug: `${slug}-${randomHex(2)}`,
        subscriptionTier: 'STARTER',
        maxSkuSlots: 5,
        maxUnitCapacity: 50,
        monthlyFeeUsd: 0,
        status: 'ACTIVE'
      };
      starterProducts = [
        {
          id: `prod_${randomHex(4)}`,
          tenantId,
          name: `${cleanStore} Essential Drop`,
          brand: cleanStore,
          category: 'Accessories',
          price: 139,
          originalPrice: null,
          rating: 4.9,
          reviewCount: 1,
          stockCount: 10,
          description: `Launch release from ${cleanStore}.`,
          highlights: ['Google Verified Store', 'Fast Dispatch'],
          colors: ['Obsidian'],
          sizes: ['One Size'],
          imageUrl: '/images/img_hero_editorial.jpg',
          accentHex: '#4F7BFF',
          isFeatured: false,
          tags: ['starter', slug]
        }
      ];
    }

    const newUser: User = {
      id: userId,
      fullName: cleanName,
      email: cleanEmail,
      passwordHash: hashPasswordWithSalt(randomHex(24)),
      role: wantsMerchant ? 'MERCHANT' : 'CUSTOMER',
      tenantId,
      tier: wantsMerchant ? 'STARTER STORE' : 'VERVE MEMBER',
      loyaltyPoints: 250,
      acceptedTermsVersion: LEGAL_POLICIES.termsVersion,
      acceptedPrivacyVersion: LEGAL_POLICIES.privacyVersion,
      consentAcceptedAt: nowTs,
      marketingOptIn: Boolean(input.marketingOptIn),
      savedAddress: '418 Mercer St, Apt 6B',
      savedCityZip: 'New York, NY 10013',
      phone: '+1 (212) 555-0199',
      defaultCardLast4: '4242',
      defaultCardBrand: 'Visa',
      authProvider: 'GOOGLE',
      googleSubjectId: cleanSub,
      emailVerified: true,
      ownershipVerified: false,
      trustedDeviceFingerprint: deviceFingerprint,
      failedLoginAttempts: 0,
      lockedUntil: null,
      fraudRiskScore: 2,
      accountLocked: false
    };

    const { code, challenge } = createOtpChallenge(cleanEmail, 'GOOGLE_OWNERSHIP', nowTs);
    const welcomeMail = buildSignupEmail({
      email: cleanEmail,
      fullName: cleanName,
      authProvider: 'GOOGLE',
      role: newUser.role
    });
    const otpMail = buildOtpEmail({
      email: cleanEmail,
      fullName: cleanName,
      otpCode: code,
      purpose: 'Google Account Ownership Confirmation'
    });

    setPendingOtpChallenge({ email: cleanEmail, purpose: 'GOOGLE_OWNERSHIP', demoCode: code });
    setState((prev) => ({
      ...prev,
      users: [...prev.users, newUser],
      tenants: newTenant ? [...prev.tenants, newTenant] : prev.tenants,
      products: starterProducts.length ? [...starterProducts, ...prev.products] : prev.products,
      emails: [otpMail, welcomeMail, ...prev.emails],
      otpChallenges: [challenge, ...prev.otpChallenges],
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: userId,
          action: 'GOOGLE_SIGNUP_CONSENT',
          targetId: cleanEmail,
          details: `Google subject ${cleanSub.slice(0, 8)} accepted Privacy & Terms v${LEGAL_POLICIES.termsVersion}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ],
      settings: { ...prev.settings, loggedInUserId: userId }
    }));

    showToast('Google account created! Complete the 6-digit OTP ownership check.');
    return { ok: true, requiresOtp: true };
  };

  const requestOwnershipOtp = (email: string, purpose: OtpPurpose = 'ACCOUNT_OWNERSHIP') => {
    const clean = email.trim().toLowerCase();
    const user = state.users.find((u) => u.email.toLowerCase() === clean);
    if (!user) return { ok: false, message: `No account found for ${clean}` };
    const nowTs = Date.now();
    const { code, challenge } = createOtpChallenge(clean, purpose, nowTs);
    const otpMail = buildOtpEmail({
      email: clean,
      fullName: user.fullName,
      otpCode: code,
      purpose: purpose.replace('_', ' ')
    });
    setPendingOtpChallenge({ email: clean, purpose, demoCode: code });
    setState((prev) => ({
      ...prev,
      otpChallenges: [challenge, ...prev.otpChallenges.filter((c) => c.email !== clean || c.verified)],
      emails: [otpMail, ...prev.emails]
    }));
    showToast(`New 6-digit OTP sent to ${clean} (view in Security Inbox)`);
    return { ok: true, message: `6-digit ownership verification code sent to ${clean}` };
  };

  const verifyOwnershipOtp = (email: string, code: string): { ok: boolean; error?: string } => {
    const clean = email.trim().toLowerCase();
    const nowTs = Date.now();
    const challenge = state.otpChallenges.find((c) => c.email === clean && !c.verified);
    if (!challenge) {
      return { ok: false, error: 'No active OTP challenge found. Request a new 6-digit code.' };
    }
    const res = verifyOtpChallenge(challenge, code, nowTs);
    if (!res.ok) {
      const locked = Boolean(res.locked);
      const user = state.users.find((u) => u.email.toLowerCase() === clean);
      const fraudMail =
        locked && user
          ? buildFraudAlertEmail({
              email: user.email,
              fullName: user.fullName,
              reason: 'OTP brute-force threshold (5 failed verification codes) reached. Account protected.',
              riskScore: 90,
              deviceFingerprint,
              accountLocked: true
            })
          : null;

      setState((prev) => ({
        ...prev,
        otpChallenges: prev.otpChallenges.map((c) =>
          c.id === challenge.id ? { ...c, attempts: c.attempts + 1 } : c
        ),
        users:
          locked && user
            ? prev.users.map((u) =>
                u.id === user.id
                  ? { ...u, accountLocked: true, lockedUntil: nowTs + LOCKOUT_DURATION_MS, fraudRiskScore: 90 }
                  : u
              )
            : prev.users,
        emails: fraudMail ? [fraudMail, ...prev.emails] : prev.emails,
        securityEvents: locked
          ? [
              {
                id: `sec_${nowTs}_${randomHex(3)}`,
                userId: user?.id ?? null,
                email: clean,
                eventType: 'OTP_BRUTE_FORCE_LOCK',
                severity: 'HIGH',
                riskScore: 90,
                description: '5 failed OTP ownership attempts triggered automatic account lock.',
                deviceFingerprint,
                resolved: false,
                createdAt: nowTs
              },
              ...prev.securityEvents
            ]
          : prev.securityEvents
      }));
      if (res.expired) return { ok: false, error: 'OTP expired (5-minute limit). Request a new code.' };
      if (locked) return { ok: false, error: 'Too many failed OTP attempts. Account locked and Fraud Alert sent.' };
      return { ok: false, error: `Invalid 6-digit code (${res.remainingAttempts} attempts remaining).` };
    }

    setPendingOtpChallenge(null);
    setState((prev) => ({
      ...prev,
      otpChallenges: prev.otpChallenges.map((c) => (c.id === challenge.id ? { ...c, verified: true } : c)),
      users: prev.users.map((u) =>
        u.email.toLowerCase() === clean
          ? {
              ...u,
              ownershipVerified: true,
              emailVerified: true,
              trustedDeviceFingerprint: deviceFingerprint,
              failedLoginAttempts: 0
            }
          : u
      ),
      securityEvents: [
        {
          id: `sec_${nowTs}_${randomHex(3)}`,
          userId: prev.users.find((u) => u.email.toLowerCase() === clean)?.id ?? null,
          email: clean,
          eventType: 'OWNERSHIP_VERIFIED',
          severity: 'LOW',
          riskScore: 0,
          description: `Confirmed ownership & bound trusted device ${deviceFingerprint}.`,
          deviceFingerprint,
          resolved: true,
          createdAt: nowTs
        },
        ...prev.securityEvents
      ]
    }));
    showToast('Account ownership confirmed!');
    return { ok: true };
  };

  const signOut = () => {
    setPendingOtpChallenge(null);
    setState((prev) => ({ ...prev, settings: { ...prev.settings, loggedInUserId: null } }));
    showToast('Signed out');
  };

  const requestPasswordReset = (email: string) => {
    const clean = email.trim().toLowerCase();
    const user = state.users.find((u) => u.email.toLowerCase() === clean);
    if (!user) return { ok: false, message: `No account found for ${clean}` };
    const nowTs = Date.now();
    const { code, challenge } = createOtpChallenge(clean, 'PASSWORD_RESET', nowTs);
    const otpMail = buildOtpEmail({
      email: clean,
      fullName: user.fullName,
      otpCode: code,
      purpose: 'Password Reset Confirmation'
    });
    setState((prev) => ({
      ...prev,
      otpChallenges: [challenge, ...prev.otpChallenges.filter((c) => c.email !== clean || c.verified)],
      emails: [otpMail, ...prev.emails]
    }));
    return { ok: true, demoCode: code, message: `6-digit verification code dispatched to ${clean} (Security Inbox)` };
  };

  const resetPassword = (email: string, code: string, newPassword: string) => {
    const clean = email.trim().toLowerCase();
    const challenge = state.otpChallenges.find(
      (c) => c.email === clean && c.purpose === 'PASSWORD_RESET' && !c.verified
    );
    if (!challenge) {
      return { ok: false, error: 'No active password reset code found' };
    }
    const verify = verifyOtpChallenge(challenge, code);
    if (!verify.ok) {
      return { ok: false, error: verify.expired ? 'Code expired (5 min TTL)' : 'Invalid verification code' };
    }
    if (newPassword.length < 8) {
      return { ok: false, error: 'New password must be at least 8 characters' };
    }
    const nextHash = hashPasswordWithSalt(newPassword);
    setState((prev) => ({
      ...prev,
      otpChallenges: prev.otpChallenges.map((c) => (c.id === challenge.id ? { ...c, verified: true } : c)),
      users: prev.users.map((u) =>
        u.email.toLowerCase() === clean ? { ...u, passwordHash: nextHash, failedLoginAttempts: 0 } : u
      )
    }));
    showToast('Password updated. Sign in with your new password.');
    return { ok: true };
  };

  const markEmailRead = (emailId: string) => {
    setState((prev) => ({
      ...prev,
      emails: prev.emails.map((e) => (e.id === emailId ? { ...e, isRead: true } : e))
    }));
  };

  const resolveSecurityEvent = (eventId: string) => {
    setState((prev) => ({
      ...prev,
      securityEvents: prev.securityEvents.map((ev) => (ev.id === eventId ? { ...ev, resolved: true } : ev))
    }));
    showToast('Security alert marked resolved');
  };

  const lockAccountEmergency = () => {
    if (!currentUser) return;
    const nowTs = Date.now();
    const alertMail = buildFraudAlertEmail({
      email: currentUser.email,
      fullName: currentUser.fullName,
      reason: 'Emergency account freeze initiated by account owner. Checkout and sign-ins suspended until admin review.',
      riskScore: 95,
      deviceFingerprint,
      accountLocked: true
    });
    const ev: SecurityEvent = {
      id: `sec_${nowTs}_${randomHex(3)}`,
      userId: currentUser.id,
      email: currentUser.email,
      eventType: 'OWNER_EMERGENCY_LOCK',
      severity: 'CRITICAL',
      riskScore: 95,
      description: 'Account owner triggered emergency self-lock.',
      deviceFingerprint,
      resolved: false,
      createdAt: nowTs
    };
    setState((prev) => ({
      ...prev,
      users: prev.users.map((u) =>
        u.id === currentUser.id ? { ...u, accountLocked: true, fraudRiskScore: 95 } : u
      ),
      emails: [alertMail, ...prev.emails],
      securityEvents: [ev, ...prev.securityEvents]
    }));
    showToast('Account frozen by Emergency Shield');
  };

  const adminUnlockAccount = (userId: string) => {
    if (currentUser?.role !== 'ADMIN') {
      return { ok: false, error: 'Forbidden: Admin privileges required' };
    }
    const target = state.users.find((u) => u.id === userId);
    if (!target) return { ok: false, error: 'User not found' };
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      users: prev.users.map((u) =>
        u.id === userId
          ? { ...u, accountLocked: false, lockedUntil: null, failedLoginAttempts: 0, fraudRiskScore: 10 }
          : u
      ),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'ADMIN_UNLOCKED_ACCOUNT',
          targetId: target.email,
          details: `Cleared fraud lockout for ${target.email}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`Unlocked ${target.email}`);
    return { ok: true };
  };

  const acceptLegalConsent = (marketingOptIn: boolean) => {
    if (!currentUser) return;
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      users: prev.users.map((u) =>
        u.id === currentUser.id
          ? {
              ...u,
              acceptedTermsVersion: LEGAL_POLICIES.termsVersion,
              acceptedPrivacyVersion: LEGAL_POLICIES.privacyVersion,
              consentAcceptedAt: nowTs,
              marketingOptIn
            }
          : u
      ),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'LEGAL_CONSENT_UPDATED',
          targetId: currentUser.id,
          details: `Confirmed Privacy v${LEGAL_POLICIES.privacyVersion} & Terms v${LEGAL_POLICIES.termsVersion} (marketing=${marketingOptIn})`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast('Privacy & Terms consent preferences saved');
  };

  const updateAddress = (address: string, cityZip: string, phone: string) => {
    if (!currentUser) return;
    setState((prev) => ({
      ...prev,
      users: prev.users.map((u) =>
        u.id === currentUser.id
          ? { ...u, savedAddress: address.trim(), savedCityZip: cityZip.trim(), phone: phone.trim() }
          : u
      )
    }));
    showToast('Shipping address updated');
  };

  const openProduct = (productId: string) => {
    const product = state.products.find((p) => p.id === productId);
    if (product) {
      const act: UserActivity = {
        id: `act_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        productId: product.id,
        category: product.category,
        actionType: 'VIEW',
        weight: 2,
        timestamp: Date.now()
      };
      setState((prev) => ({ ...prev, activities: [act, ...prev.activities].slice(0, 60) }));
    }
    navigate('product', productId);
  };

  const toggleWishlist = (productId: string) => {
    const product = state.products.find((p) => p.id === productId);
    setState((prev) => {
      const exists = prev.wishlistIds.includes(productId);
      const nextWish = exists ? prev.wishlistIds.filter((id) => id !== productId) : [...prev.wishlistIds, productId];
      const nextActs =
        !exists && product
          ? [
              {
                id: `act_${Date.now()}`,
                productId,
                category: product.category,
                actionType: 'FAVORITE' as const,
                weight: 3,
                timestamp: Date.now()
              },
              ...prev.activities
            ]
          : prev.activities;
      return { ...prev, wishlistIds: nextWish, activities: nextActs };
    });
  };

  const addToCart = (product: Product, color: string, size: string, qty = 1) => {
    const safeQty = Math.min(Math.max(1, qty), Math.max(1, product.stockCount));
    setState((prev) => {
      const existing = prev.cart.find(
        (c) => c.productId === product.id && c.selectedColor === color && c.selectedSize === size
      );
      const nextCart = existing
        ? prev.cart.map((c) =>
            c.id === existing.id ? { ...c, quantity: Math.min(c.quantity + safeQty, product.stockCount) } : c
          )
        : [
            ...prev.cart,
            {
              id: `cart_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
              productId: product.id,
              selectedColor: color,
              selectedSize: size,
              quantity: safeQty
            }
          ];
      const act: UserActivity = {
        id: `act_${Date.now()}`,
        productId: product.id,
        category: product.category,
        actionType: 'CART',
        weight: 4,
        timestamp: Date.now()
      };
      return { ...prev, cart: nextCart, activities: [act, ...prev.activities].slice(0, 60) };
    });
    showToast(`Added ${product.name} to Bag`);
  };

  const updateCartQty = (cartItemId: string, qty: number) => {
    if (qty <= 0) {
      removeCartItem(cartItemId);
      return;
    }
    setState((prev) => ({
      ...prev,
      cart: prev.cart.map((c) => (c.id === cartItemId ? { ...c, quantity: Math.min(qty, 50) } : c))
    }));
  };

  const removeCartItem = (cartItemId: string) => {
    setState((prev) => ({ ...prev, cart: prev.cart.filter((c) => c.id !== cartItemId) }));
  };

  const saveCartForLater = (line: CartLineItem) => {
    setState((prev) => ({
      ...prev,
      wishlistIds: prev.wishlistIds.includes(line.product.id)
        ? prev.wishlistIds
        : [...prev.wishlistIds, line.product.id],
      cart: prev.cart.filter((c) => c.id !== line.cartItem.id)
    }));
    showToast(`Saved ${line.product.name} to Wishlist`);
  };

  const submitReview = (productId: string, rating: number, comment: string) => {
    const clean = comment.trim().slice(0, 500);
    if (!clean) return;
    const review: ProductReview = {
      id: `rev_${Date.now()}`,
      productId,
      authorName: currentUser?.fullName ?? 'Verve Member',
      rating: Math.min(5, Math.max(1, rating)),
      comment: clean,
      createdAt: Date.now()
    };
    setState((prev) => ({ ...prev, reviews: [review, ...prev.reviews] }));
    showToast('Review posted');
  };

  const placeOrder = (input: {
    shippingAddress: string;
    deliverySpeed: string;
    paymentMethod: PaymentMethodType;
    cardHolder: string;
    cardNumber: string;
    cardExpiry: string;
    cardCvc: string;
    useSavedCard: boolean;
    momoProvider: MobileMoneyProvider;
    momoPhone: string;
    momoPin: string;
  }): { ok: boolean; order?: Order; error?: string } => {
    if (!currentUser) return { ok: false, error: 'Sign in required to place an order' };
    if (currentUser.accountLocked) {
      return { ok: false, error: 'Checkout blocked: your account is locked by Fraud Shield.' };
    }
    if (!currentUser.ownershipVerified) {
      return { ok: false, error: 'Complete 6-digit account ownership OTP verification before checking out.' };
    }
    if (cartLines.length === 0) return { ok: false, error: 'Your bag is empty' };
    const cleanAddress = input.shippingAddress.trim();
    if (cleanAddress.length < 6) return { ok: false, error: 'Enter a valid shipping address' };

    for (const line of cartLines) {
      if (line.cartItem.quantity > line.product.stockCount) {
        return { ok: false, error: `Insufficient stock for ${line.product.name}` };
      }
      const tenant = state.tenants.find((t) => t.id === line.product.tenantId);
      if (tenant && tenant.status !== 'ACTIVE') {
        return { ok: false, error: `Store ${tenant.storeName} is currently suspended` };
      }
    }

    const totals = calculateOrderTotals(cartLines, appliedPromoCode, input.deliverySpeed, currentUser.loyaltyPoints);
    const nowTs = Date.now();
    const checkoutFraud = evaluateCheckoutFraud(currentUser, state.orders, totals.totalAmount, nowTs);
    if (checkoutFraud.shouldLockAccount) {
      const fraudMail = buildFraudAlertEmail({
        email: currentUser.email,
        fullName: currentUser.fullName,
        reason: checkoutFraud.reasons.join(' • '),
        riskScore: checkoutFraud.riskScore,
        deviceFingerprint,
        accountLocked: true
      });
      const ev: SecurityEvent = {
        id: `sec_${nowTs}_${randomHex(3)}`,
        userId: currentUser.id,
        email: currentUser.email,
        eventType: 'CHECKOUT_FRAUD_BLOCK',
        severity: checkoutFraud.severity,
        riskScore: checkoutFraud.riskScore,
        description: checkoutFraud.reasons.join(' • '),
        deviceFingerprint,
        resolved: false,
        createdAt: nowTs
      };
      setState((prev) => ({
        ...prev,
        users: prev.users.map((u) =>
          u.id === currentUser.id
            ? { ...u, accountLocked: true, fraudRiskScore: checkoutFraud.riskScore }
            : u
        ),
        emails: [fraudMail, ...prev.emails],
        securityEvents: [ev, ...prev.securityEvents]
      }));
      return {
        ok: false,
        error: `Checkout blocked by Fraud Shield: ${checkoutFraud.reasons[0]}`
      };
    }

    let paymentBrand = currentUser.defaultCardBrand;
    let paymentLast4 = currentUser.defaultCardLast4;
    let paymentRef = `pi_${randomHex(5)}`;

    if (input.paymentMethod === 'STRIPE_CARD') {
      if (!input.useSavedCard) {
        if (input.cardHolder.trim().length < 2) return { ok: false, error: 'Enter cardholder name' };
        if (!isValidLuhn(input.cardNumber)) return { ok: false, error: 'Invalid card number (Luhn check failed)' };
        if (!/^\d{2}\/\d{2}$/.test(input.cardExpiry.trim())) return { ok: false, error: 'Use MM/YY card expiry' };
        if (!/^\d{3,4}$/.test(input.cardCvc.trim())) return { ok: false, error: 'Enter 3 or 4 digit CVC' };
        paymentBrand = detectCardBrand(input.cardNumber);
        paymentLast4 = input.cardNumber.replace(/\D/g, '').slice(-4);
      }
    } else {
      const momoCheck = validateMobileMoney(input.momoPhone, input.momoPin);
      if (!momoCheck.ok) return { ok: false, error: momoCheck.error };
      paymentBrand =
        input.momoProvider === 'MTN_MOMO'
          ? 'MTN MoMo'
          : input.momoProvider === 'TELECEL_CASH'
            ? 'Telecel Cash'
            : input.momoProvider === 'AIRTELTIGO'
              ? 'AirtelTigo Money'
              : 'M-Pesa';
      paymentLast4 = momoCheck.last4;
      paymentRef = `momo_${randomHex(5)}`;
    }

    const orderNum = `VRV-${Math.floor(10000 + Math.random() * 89999)}`;
    const tracking = `1Z999VRV${Math.floor(10000000 + Math.random() * 89999999)}`;
    const eta =
      input.deliverySpeed === 'Same-Day Courier'
        ? 'Today by 8:30 PM'
        : input.deliverySpeed === 'Express Air'
          ? 'Tomorrow by 2:00 PM'
          : 'In 2–3 business days';

    const newOrder: Order = {
      orderNumber: orderNum,
      userId: currentUser.id,
      tenantId: cartLines[0].product.tenantId,
      totalAmount: totals.totalAmount,
      subtotal: totals.subtotal,
      shippingFee: totals.shippingFee,
      discountAmount: totals.discountAmount,
      status: 'PLACED',
      approvalStatus: 'PENDING_APPROVAL',
      approvedByAdminId: null,
      refundReason: null,
      refundedAt: null,
      paymentMethod: input.paymentMethod,
      paymentBrand,
      paymentLast4,
      trackingCode: tracking,
      carrier: input.deliverySpeed === 'Standard Ground' ? 'Verve Ground' : 'Verve Priority Air',
      estimatedDelivery: eta,
      shippingAddress: cleanAddress,
      stripePaymentIntentId: paymentRef,
      itemsSummary: cartLines.map((l) => `${l.product.name} (${l.cartItem.quantity}x)`).join(' • '),
      createdAt: nowTs,
      updatedAt: nowTs,
      timeline: [
        {
          id: `ev_${nowTs}_1`,
          stage: 'PLACED',
          title: input.paymentMethod === 'MOBILE_MONEY' ? 'Mobile Money Authorized' : 'Stripe Payment Authorized',
          location: `${paymentBrand} •••• ${paymentLast4}`,
          description: 'Awaiting platform admin verification before dispatch',
          timestamp: nowTs,
          isCompleted: true
        },
        {
          id: `ev_${nowTs}_2`,
          stage: 'PACKED',
          title: 'Packing at Fulfillment Hub',
          location: 'Newark Automated Depot, NJ',
          description: 'Preparing items for dispatch',
          timestamp: nowTs,
          isCompleted: false
        },
        {
          id: `ev_${nowTs}_3`,
          stage: 'IN_TRANSIT',
          title: 'In Transit',
          location: 'Regional Sorting Facility',
          description: 'Awaiting carrier scan',
          timestamp: nowTs,
          isCompleted: false
        },
        {
          id: `ev_${nowTs}_4`,
          stage: 'OUT_FOR_DELIVERY',
          title: 'Out for Delivery',
          location: 'Local Courier Fleet',
          description: 'Courier dispatch pending',
          timestamp: nowTs,
          isCompleted: false
        },
        {
          id: `ev_${nowTs}_5`,
          stage: 'DELIVERED',
          title: 'Delivered',
          location: cleanAddress,
          description: 'Delivery confirmation pending',
          timestamp: nowTs,
          isCompleted: false
        }
      ]
    };

    const earnedPoints = Math.max(10, Math.round(totals.totalAmount * 10));
    const deductedPoints = totals.usedLoyaltyRedemption ? 500 : 0;
    const orderEmail = buildOrderConfirmationEmail({
      email: currentUser.email,
      fullName: currentUser.fullName,
      order: newOrder,
      currency: state.settings.currency
    });

    setState((prev) => {
      const qtyByProduct = new Map(cartLines.map((l) => [l.product.id, l.cartItem.quantity]));
      return {
        ...prev,
        products: prev.products.map((p) => {
          const bought = qtyByProduct.get(p.id) ?? 0;
          return bought > 0 ? { ...p, stockCount: Math.max(0, p.stockCount - bought) } : p;
        }),
        users: prev.users.map((u) =>
          u.id === currentUser.id
            ? {
                ...u,
                loyaltyPoints: Math.max(0, u.loyaltyPoints - deductedPoints + earnedPoints),
                defaultCardBrand: input.paymentMethod === 'STRIPE_CARD' ? paymentBrand : u.defaultCardBrand,
                defaultCardLast4: input.paymentMethod === 'STRIPE_CARD' ? paymentLast4 : u.defaultCardLast4,
                fraudRiskScore: checkoutFraud.riskScore
              }
            : u
        ),
        orders: [newOrder, ...prev.orders],
        emails: [orderEmail, ...prev.emails],
        messages: [
          ...prev.messages,
          {
            id: `msg_${nowTs}`,
            orderNumber: orderNum,
            sender: 'AGENT',
            message: `Order ${orderNum} authorized via ${paymentBrand} (•••• ${paymentLast4}). Tracking ${tracking} is active!`,
            timestamp: nowTs
          }
        ],
        cart: []
      };
    });
    setAppliedPromoCode('');
    showToast(`Order ${orderNum} placed & confirmation email sent (+${earnedPoints} loyalty pts)`);
    return { ok: true, order: newOrder };
  };

  const reorderOrder = (order: Order) => {
    const matched = state.products.filter((p) => order.itemsSummary.toLowerCase().includes(p.name.toLowerCase()));
    const toAdd = matched.length > 0 ? matched : state.products.slice(0, 1);
    toAdd.forEach((p) => addToCart(p, p.colors[0] ?? 'Default', p.sizes[0] ?? 'One Size', 1));
    navigate('bag');
  };

  const advanceShipmentStage = (orderNumber: string): string | null => {
    const order = state.orders.find((o) => o.orderNumber === orderNumber);
    if (!order) return null;
    if (order.approvalStatus === 'REFUNDED') return 'Order refunded';
    if (order.approvalStatus === 'PENDING_APPROVAL') return 'Awaiting admin transaction approval';
    const nextStage = order.timeline.find((e) => !e.isCompleted);
    if (!nextStage) return 'Already delivered';
    const nowTs = Date.now();
    const recipient = state.users.find((u) => u.id === order.userId);
    const updatedOrder: Order = {
      ...order,
      status: nextStage.stage,
      updatedAt: nowTs,
      timeline: order.timeline.map((ev) =>
        ev.id === nextStage.id ? { ...ev, isCompleted: true, timestamp: nowTs } : ev
      )
    };
    const shouldSendArrival =
      nextStage.stage === 'OUT_FOR_DELIVERY' || nextStage.stage === 'DELIVERED';
    const arrivalMail =
      shouldSendArrival && recipient
        ? buildOrderArrivalEmail({
            email: recipient.email,
            fullName: recipient.fullName,
            order: updatedOrder,
            stageTitle: nextStage.title,
            location: nextStage.location
          })
        : null;

    setState((prev) => ({
      ...prev,
      orders: prev.orders.map((o) => (o.orderNumber === orderNumber ? updatedOrder : o)),
      emails: arrivalMail ? [arrivalMail, ...prev.emails] : prev.emails,
      messages: [
        ...prev.messages,
        {
          id: `msg_${nowTs}`,
          orderNumber,
          sender: 'SYSTEM',
          message: `Live Telemetry: ${nextStage.title} — ${nextStage.location}`,
          timestamp: nowTs
        }
      ]
    }));
    showToast(
      arrivalMail
        ? `${orderNumber}: ${nextStage.title} (Arrival email sent)`
        : `${orderNumber}: ${nextStage.title}`
    );
    return nextStage.title;
  };

  const sendSupportMessage = (orderNumber: string, text: string) => {
    const clean = text.trim().slice(0, 1000);
    if (!clean) return;
    const nowTs = Date.now();
    const lower = clean.toLowerCase();
    const reply =
      lower.includes('where') || lower.includes('track') || lower.includes('eta')
        ? 'Your package is tracked in real time. Tap "Sync Update" to pull the latest courier telemetry scan.'
        : lower.includes('refund') || lower.includes('return')
          ? 'Refund requests are reviewed by Platform Admin and returned directly to your Stripe card or Mobile Money wallet.'
          : `Thanks! I've attached your note to order ${orderNumber} and our fulfillment concierge is monitoring it.`;

    setState((prev) => ({
      ...prev,
      messages: [
        ...prev.messages,
        { id: `msg_${nowTs}_u`, orderNumber, sender: 'USER', message: clean, timestamp: nowTs },
        { id: `msg_${nowTs}_a`, orderNumber, sender: 'AGENT', message: reply, timestamp: nowTs + 300 }
      ]
    }));
  };

  const launchMerchantStore = (storeName: string) => {
    if (!currentUser) return { ok: false, error: 'Sign in required' };
    const clean = storeName.trim();
    if (clean.length < 3 || clean.length > 48) {
      return { ok: false, error: 'Store name must be 3–48 characters' };
    }
    const tenantId = `tenant_${Math.random().toString(36).slice(2, 10)}`;
    const nowTs = Date.now();
    const tenant: Tenant = {
      id: tenantId,
      ownerUserId: currentUser.id,
      storeName: clean,
      slug: clean.toLowerCase().replace(/[^a-z0-9]+/g, '-'),
      subscriptionTier: 'STARTER',
      maxSkuSlots: 5,
      maxUnitCapacity: 50,
      monthlyFeeUsd: 0,
      status: 'ACTIVE'
    };
    const starterProduct: Product = {
      id: `prod_${Math.random().toString(36).slice(2, 9)}`,
      tenantId,
      name: `${clean} Edition Drop`,
      brand: clean,
      category: 'Accessories',
      price: 115,
      originalPrice: null,
      rating: 4.8,
      reviewCount: 1,
      stockCount: 12,
      description: `Flagship starter drop from ${clean}.`,
      highlights: ['Starter Inventory', 'Limited Batch'],
      colors: ['Obsidian'],
      sizes: ['One Size'],
      imageUrl: '/images/img_hero_editorial.jpg',
      accentHex: '#4F7BFF',
      isFeatured: false,
      tags: ['starter', clean.toLowerCase()]
    };
    setState((prev) => ({
      ...prev,
      tenants: [...prev.tenants, tenant],
      products: [starterProduct, ...prev.products],
      users: prev.users.map((u) =>
        u.id === currentUser.id
          ? { ...u, tenantId, role: u.role === 'ADMIN' ? 'ADMIN' : 'MERCHANT', tier: 'STARTER STORE' }
          : u
      ),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'TENANT_PROVISIONED',
          targetId: tenantId,
          details: `Launched Starter store ${clean}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`${clean} storefront launched!`);
    return { ok: true };
  };

  const addMerchantProduct = (input: {
    tenantId: string;
    name: string;
    category: string;
    price: number;
    stockCount: number;
    description: string;
  }) => {
    if (!currentUser) return { ok: false, error: 'Sign in required' };
    const tenant = state.tenants.find((t) => t.id === input.tenantId);
    if (!tenant) return { ok: false, error: 'Store not found' };
    if (currentUser.role !== 'ADMIN' && tenant.ownerUserId !== currentUser.id) {
      return { ok: false, error: 'Forbidden: you do not own this store' };
    }
    if (tenant.status !== 'ACTIVE') return { ok: false, error: 'Store is currently suspended' };

    const tenantProds = state.products.filter((p) => p.tenantId === input.tenantId);
    const totalUnits = tenantProds.reduce((s, p) => s + p.stockCount, 0);
    if (tenantProds.length + 1 > tenant.maxSkuSlots) {
      return { ok: false, error: `SKU limit reached (${tenant.maxSkuSlots}). Upgrade your storage tier.` };
    }
    if (totalUnits + input.stockCount > tenant.maxUnitCapacity) {
      return { ok: false, error: `Unit capacity exceeded (${tenant.maxUnitCapacity}). Upgrade storage tier.` };
    }

    const newProd: Product = {
      id: `prod_${Math.random().toString(36).slice(2, 9)}`,
      tenantId: input.tenantId,
      name: input.name.trim(),
      brand: tenant.storeName,
      category: input.category,
      price: input.price,
      originalPrice: null,
      rating: 4.9,
      reviewCount: 0,
      stockCount: input.stockCount,
      description: input.description.trim() || `Curated release from ${tenant.storeName}.`,
      highlights: ['Verified Storefront', 'Fast Dispatch'],
      colors: ['Obsidian', 'Silver'],
      sizes: ['One Size'],
      imageUrl:
        input.category === 'Audio'
          ? '/images/img_prod_audio.jpg'
          : input.category === 'Wearables'
            ? '/images/img_prod_watch.jpg'
            : input.category === 'Footwear'
              ? '/images/img_prod_sneaker.jpg'
              : '/images/img_hero_editorial.jpg',
      accentHex: '#4F7BFF',
      isFeatured: false,
      tags: [input.category.toLowerCase(), tenant.slug]
    };

    setState((prev) => ({ ...prev, products: [newProd, ...prev.products] }));
    showToast(`Added ${newProd.name} to ${tenant.storeName}`);
    return { ok: true };
  };

  const restockProduct = (tenantId: string, productId: string, delta: number) => {
    if (!currentUser) return { ok: false, error: 'Sign in required' };
    const tenant = state.tenants.find((t) => t.id === tenantId);
    if (!tenant) return { ok: false, error: 'Store not found' };
    if (currentUser.role !== 'ADMIN' && tenant.ownerUserId !== currentUser.id) {
      return { ok: false, error: 'Forbidden: cross-tenant access denied' };
    }
    const tenantProds = state.products.filter((p) => p.tenantId === tenantId);
    const totalUnits = tenantProds.reduce((s, p) => s + p.stockCount, 0);
    if (totalUnits + delta > tenant.maxUnitCapacity) {
      return { ok: false, error: `Unit capacity limit (${tenant.maxUnitCapacity}) exceeded` };
    }
    setState((prev) => ({
      ...prev,
      products: prev.products.map((p) =>
        p.id === productId && p.tenantId === tenantId ? { ...p, stockCount: p.stockCount + delta } : p
      )
    }));
    showToast(`Restocked +${delta} units`);
    return { ok: true };
  };

  const subscribeStoragePlan = (input: {
    tenantId: string;
    plan: SubscriptionTier;
    paymentMethod: PaymentMethodType;
    momoPhone?: string;
    momoPin?: string;
  }) => {
    if (!currentUser) return { ok: false, error: 'Sign in required' };
    const tenant = state.tenants.find((t) => t.id === input.tenantId);
    if (!tenant) return { ok: false, error: 'Store not found' };
    if (currentUser.role !== 'ADMIN' && tenant.ownerUserId !== currentUser.id) {
      return { ok: false, error: 'Forbidden: cannot upgrade another tenant store' };
    }
    if (input.paymentMethod === 'MOBILE_MONEY') {
      const check = validateMobileMoney(input.momoPhone ?? '', input.momoPin ?? '');
      if (!check.ok) return { ok: false, error: check.error };
    }
    const spec = STORAGE_PLANS.find((s) => s.tierCode === input.plan)!;
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      tenants: prev.tenants.map((t) =>
        t.id === input.tenantId
          ? {
              ...t,
              subscriptionTier: spec.tierCode,
              maxSkuSlots: spec.maxSkus,
              maxUnitCapacity: spec.maxUnits,
              monthlyFeeUsd: spec.monthlyFeeUsd
            }
          : t
      ),
      users: prev.users.map((u) => (u.id === currentUser.id ? { ...u, tier: `${spec.tierCode} STORE` } : u)),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'SUBSCRIPTION_UPGRADED',
          targetId: input.tenantId,
          details: `Upgraded ${tenant.storeName} to ${spec.tierCode} (${spec.maxSkus} SKUs / ${spec.maxUnits} units)`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`Upgraded ${tenant.storeName} to ${spec.title}`);
    return { ok: true };
  };

  const approveTransaction = (orderNumber: string) => {
    if (currentUser?.role !== 'ADMIN') return { ok: false, error: 'Forbidden: Admin privileges required' };
    const order = state.orders.find((o) => o.orderNumber === orderNumber);
    if (!order) return { ok: false, error: 'Order not found' };
    if (order.approvalStatus === 'REFUNDED') return { ok: false, error: 'Cannot approve a refunded transaction' };
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      orders: prev.orders.map((o) =>
        o.orderNumber === orderNumber
          ? {
              ...o,
              approvalStatus: 'APPROVED',
              approvedByAdminId: currentUser.id,
              status: o.status === 'PLACED' ? 'PACKED' : o.status,
              estimatedDelivery: o.estimatedDelivery.includes('Pending')
                ? 'Tomorrow, 2:00 PM - 5:00 PM'
                : o.estimatedDelivery,
              updatedAt: nowTs,
              timeline: o.timeline.map((ev) =>
                ev.stage === 'PACKED' ? { ...ev, isCompleted: true, timestamp: nowTs } : ev
              )
            }
          : o
      ),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'TRANSACTION_APPROVED',
          targetId: orderNumber,
          details: `Approved ${order.paymentBrand} payment of $${order.totalAmount.toFixed(2)}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`Approved ${orderNumber}`);
    return { ok: true };
  };

  const refundTransaction = (orderNumber: string, reason: string) => {
    if (currentUser?.role !== 'ADMIN') return { ok: false, error: 'Forbidden: Admin privileges required' };
    const order = state.orders.find((o) => o.orderNumber === orderNumber);
    if (!order) return { ok: false, error: 'Order not found' };
    if (order.approvalStatus === 'REFUNDED') return { ok: false, error: 'Order already refunded' };
    const cleanReason = reason.trim() || 'Admin platform refund';
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      orders: prev.orders.map((o) =>
        o.orderNumber === orderNumber
          ? {
              ...o,
              approvalStatus: 'REFUNDED',
              status: 'REFUNDED',
              approvedByAdminId: currentUser.id,
              refundReason: cleanReason,
              refundedAt: nowTs,
              estimatedDelivery: 'Refunded',
              updatedAt: nowTs
            }
          : o
      ),
      products: prev.products.map((p) =>
        order.itemsSummary.toLowerCase().includes(p.name.toLowerCase()) ? { ...p, stockCount: p.stockCount + 1 } : p
      ),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: 'TRANSACTION_REFUNDED',
          targetId: orderNumber,
          details: `Refunded $${order.totalAmount.toFixed(2)}: ${cleanReason}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`Refund issued for ${orderNumber}`);
    return { ok: true };
  };

  const setTenantStatus = (tenantId: string, status: TenantStatus) => {
    if (currentUser?.role !== 'ADMIN') return { ok: false, error: 'Forbidden: Admin privileges required' };
    const tenant = state.tenants.find((t) => t.id === tenantId);
    if (!tenant) return { ok: false, error: 'Tenant not found' };
    const nowTs = Date.now();
    setState((prev) => ({
      ...prev,
      tenants: prev.tenants.map((t) => (t.id === tenantId ? { ...t, status } : t)),
      auditLogs: [
        {
          id: `aud_${nowTs}`,
          actorUserId: currentUser.id,
          action: status === 'SUSPENDED' ? 'TENANT_SUSPENDED' : 'TENANT_ACTIVATED',
          targetId: tenantId,
          details: `${tenant.storeName} set to ${status}`,
          createdAt: nowTs
        },
        ...prev.auditLogs
      ]
    }));
    showToast(`${tenant.storeName} is now ${status}`);
    return { ok: true };
  };

  const value: VerveContextValue = {
    route,
    routeParam,
    navigate,
    goBack,
    settings: state.settings,
    currentUser,
    currentTenant,
    users: state.users,
    tenants: state.tenants,
    products: state.products,
    cartLines,
    cartCount,
    orders: state.orders,
    messages: state.messages,
    reviews: state.reviews,
    wishlistIds: state.wishlistIds,
    recommendations,
    recentlyViewedProducts,
    auditLogs: state.auditLogs,
    emails: state.emails,
    unreadEmailCount,
    securityEvents: state.securityEvents,
    pendingOtpChallenge,
    deviceFingerprint,
    searchQuery,
    setSearchQuery,
    selectedCategory,
    setSelectedCategory,
    selectedTenantFilter,
    setSelectedTenantFilter,
    selectedPriceRange,
    setSelectedPriceRange,
    sortOption,
    setSortOption,
    appliedPromoCode,
    applyPromoCode,
    clearPromo,
    toastMessage,
    clearToast,
    showToast,
    toggleTheme,
    setTheme,
    setCurrency,
    updateSetting,
    login,
    demoLogin,
    signUp,
    authenticateWithGoogle,
    requestOwnershipOtp,
    verifyOwnershipOtp,
    signOut,
    requestPasswordReset,
    resetPassword,
    acceptLegalConsent,
    updateAddress,
    markEmailRead,
    resolveSecurityEvent,
    lockAccountEmergency,
    adminUnlockAccount,
    openProduct,
    toggleWishlist,
    addToCart,
    updateCartQty,
    removeCartItem,
    saveCartForLater,
    submitReview,
    placeOrder,
    reorderOrder,
    advanceShipmentStage,
    sendSupportMessage,
    launchMerchantStore,
    addMerchantProduct,
    restockProduct,
    subscribeStoragePlan,
    approveTransaction,
    refundTransaction,
    setTenantStatus
  };

  return <VerveContext.Provider value={value}>{children}</VerveContext.Provider>;
};

export function useVerve(): VerveContextValue {
  const ctx = useContext(VerveContext);
  if (!ctx) throw new Error('useVerve must be used within VerveProvider');
  return ctx;
}
