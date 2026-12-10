import React, { useState } from 'react';
import { ArrowLeft, CheckCircle2, Gavel, ShieldCheck, Store } from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { LEGAL_POLICIES } from '../data/seedData';

export const LoginPage: React.FC = () => {
  const { login, demoLogin, navigate } = useVerve();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const res = login(email, password);
    if (!res.ok) setError(res.error ?? 'Sign in failed');
    else navigate('home');
  };

  return (
    <div className="max-w-md mx-auto py-8 space-y-6">
      <div className="space-y-1 text-center">
        <h1 className="text-3xl font-extrabold tracking-tight">Sign in to Verve</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Shop multi-tenant storefronts, manage inventory, or review settlements.
        </p>
      </div>

      <form
        onSubmit={handleSubmit}
        className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4"
      >
        <div>
          <label className="block text-xs font-bold uppercase tracking-wider mb-1.5">Email</label>
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@verve.shop"
            className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-bold uppercase tracking-wider mb-1.5">Password</label>
          <input
            type="password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="••••••••"
            className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
        </div>
        {error && <p className="text-xs font-semibold text-rose-500">{error}</p>}
        <button
          type="submit"
          className="w-full min-h-[50px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Sign In
        </button>

        <div className="flex justify-between text-xs font-semibold pt-1">
          <button
            type="button"
            onClick={() => navigate('forgot-password')}
            className="text-alabaster-primary dark:text-obsidian-primary hover:underline"
          >
            Forgot Password?
          </button>
          <button
            type="button"
            onClick={() => navigate('signup')}
            className="text-alabaster-primary dark:text-obsidian-primary hover:underline"
          >
            Create Account
          </button>
        </div>
      </form>

      {/* 1-Tap Role Demo Switcher */}
      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-2.5">
        <p className="text-xs font-mono uppercase tracking-wider text-alabaster-muted dark:text-obsidian-muted">
          Quick Demo Accounts
        </p>
        <div className="grid grid-cols-3 gap-2">
          <button
            type="button"
            onClick={() => demoLogin('alex.morgan@verve.shop')}
            className="min-h-[40px] px-2 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold hover:border-alabaster-primary"
          >
            Customer
          </button>
          <button
            type="button"
            onClick={() => demoLogin('merchant@verve.shop')}
            className="min-h-[40px] px-2 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold hover:border-alabaster-primary"
          >
            Merchant
          </button>
          <button
            type="button"
            onClick={() => demoLogin('admin@verve.shop')}
            className="min-h-[40px] px-2 rounded-xl border border-amber-500/40 text-amber-500 text-xs font-bold"
          >
            Admin
          </button>
        </div>
      </div>
    </div>
  );
};

export const SignUpPage: React.FC = () => {
  const { signUp, navigate } = useVerve();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [registerAsMerchant, setRegisterAsMerchant] = useState(false);
  const [storeName, setStoreName] = useState('');
  const [acceptedLegal, setAcceptedLegal] = useState(false);
  const [marketingOptIn, setMarketingOptIn] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const res = signUp({
      fullName,
      email,
      password,
      registerAsMerchant,
      storeName,
      acceptedLegal,
      marketingOptIn
    });
    if (!res.ok) setError(res.error ?? 'Could not register');
    else navigate(registerAsMerchant ? 'merchant' : 'home');
  };

  return (
    <div className="max-w-md mx-auto py-6 space-y-5">
      <div className="space-y-1 text-center">
        <h1 className="text-3xl font-extrabold tracking-tight">Create Your Verve Account</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Join as a shopper or launch an instant multi-tenant storefront (+250 bonus loyalty points).
        </p>
      </div>

      <form
        onSubmit={handleSubmit}
        className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4"
      >
        <input
          type="text"
          required
          value={fullName}
          onChange={(e) => setFullName(e.target.value)}
          placeholder="Full Name"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />
        <input
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Email Address"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />
        <input
          type="password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          placeholder="Password (min 6 characters)"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />

        {/* Merchant Storefront Switch */}
        <label className="flex items-center justify-between p-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline cursor-pointer">
          <div className="flex items-center gap-2.5">
            <Store className="w-4 h-4 text-alabaster-primary dark:text-obsidian-primary" />
            <div>
              <p className="text-sm font-bold">Open a Merchant Storefront</p>
              <p className="text-[11px] text-alabaster-muted dark:text-obsidian-muted">
                Starts with Starter tier (5 SKUs / 50 units)
              </p>
            </div>
          </div>
          <input
            type="checkbox"
            checked={registerAsMerchant}
            onChange={(e) => setRegisterAsMerchant(e.target.checked)}
            className="w-4 h-4 accent-obsidian-primary"
          />
        </label>

        {registerAsMerchant && (
          <input
            type="text"
            required
            value={storeName}
            onChange={(e) => setStoreName(e.target.value)}
            placeholder="Your Storefront Name (e.g. Atelier Kai)"
            className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-primary/60 dark:border-obsidian-primary/60 bg-transparent text-sm"
          />
        )}

        {/* Mandatory Privacy Policy & Terms Consent Gate */}
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline p-3.5 space-y-2.5 bg-alabaster-variant/50 dark:bg-obsidian-variant/50">
          <label className="flex items-start gap-2.5 text-xs leading-relaxed cursor-pointer">
            <input
              type="checkbox"
              checked={acceptedLegal}
              onChange={(e) => setAcceptedLegal(e.target.checked)}
              className="mt-0.5 w-4 h-4 accent-obsidian-primary shrink-0"
            />
            <span>
              I accept the <strong>Verve Privacy Policy</strong> and <strong>Terms of Service</strong> (v
              {LEGAL_POLICIES.termsVersion}). Required to create an account.
            </span>
          </label>
          <div className="flex gap-3 pl-6 text-xs font-bold text-alabaster-primary dark:text-obsidian-primary">
            <button type="button" onClick={() => navigate('legal', 'privacy')} className="hover:underline">
              Read Privacy Policy
            </button>
            <button type="button" onClick={() => navigate('legal', 'terms')} className="hover:underline">
              Read Terms
            </button>
          </div>
          <label className="flex items-center justify-between pt-1.5 border-t border-alabaster-outline/60 dark:border-obsidian-outline/60 text-xs cursor-pointer">
            <span className="text-alabaster-muted dark:text-obsidian-muted">Member drops &amp; promo emails</span>
            <input
              type="checkbox"
              checked={marketingOptIn}
              onChange={(e) => setMarketingOptIn(e.target.checked)}
              className="w-4 h-4 accent-obsidian-primary"
            />
          </label>
        </div>

        {error && <p className="text-xs font-semibold text-rose-500">{error}</p>}

        <button
          type="submit"
          disabled={!acceptedLegal}
          className="w-full min-h-[52px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold disabled:opacity-40 transition-opacity"
        >
          Accept &amp; Create Account
        </button>

        <p className="text-center text-xs text-alabaster-muted dark:text-obsidian-muted">
          Already a member?{' '}
          <button
            type="button"
            onClick={() => navigate('login')}
            className="text-alabaster-primary dark:text-obsidian-primary font-bold hover:underline"
          >
            Sign In
          </button>
        </p>
      </form>
    </div>
  );
};

export const ForgotPasswordPage: React.FC = () => {
  const { requestPasswordReset, navigate } = useVerve();
  const [email, setEmail] = useState('');
  const [demoCode, setDemoCode] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const handleRequest = (e: React.FormEvent) => {
    e.preventDefault();
    const res = requestPasswordReset(email);
    setMessage(res.message);
    if (res.ok && res.demoCode) setDemoCode(res.demoCode);
  };

  return (
    <div className="max-w-md mx-auto py-8 space-y-5">
      <button
        type="button"
        onClick={() => navigate('login')}
        className="inline-flex items-center gap-1.5 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Sign In
      </button>
      <h1 className="text-2xl font-extrabold">Forgot Password</h1>
      <form
        onSubmit={handleRequest}
        className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4"
      >
        <input
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Registered email address"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />
        <button
          type="submit"
          className="w-full min-h-[48px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Send 6-Digit Security Code
        </button>
        {message && <p className="text-xs font-semibold text-emerald-500">{message}</p>}
        {demoCode && (
          <div className="p-3 rounded-xl bg-amber-500/12 border border-amber-500/30 space-y-2">
            <p className="text-xs font-mono">Demo Security OTP: {demoCode}</p>
            <button
              type="button"
              onClick={() => navigate('reset-password', `${email}|${demoCode}`)}
              className="text-xs font-bold text-alabaster-primary dark:text-obsidian-primary hover:underline"
            >
              Continue to Password Reset →
            </button>
          </div>
        )}
      </form>
    </div>
  );
};

export const ResetPasswordPage: React.FC = () => {
  const { routeParam, resetPassword, navigate } = useVerve();
  const [defaultEmail = '', defaultCode = ''] = (routeParam ?? '').split('|');
  const [email, setEmail] = useState(defaultEmail);
  const [code, setCode] = useState(defaultCode);
  const [newPass, setNewPass] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleReset = (e: React.FormEvent) => {
    e.preventDefault();
    const res = resetPassword(email, code, newPass);
    if (!res.ok) setError(res.error ?? 'Reset failed');
    else navigate('login');
  };

  return (
    <div className="max-w-md mx-auto py-8 space-y-5">
      <h1 className="text-2xl font-extrabold">Reset Password</h1>
      <form
        onSubmit={handleReset}
        className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4"
      >
        <input
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Email"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />
        <input
          type="text"
          required
          value={code}
          onChange={(e) => setCode(e.target.value)}
          placeholder="6-digit OTP code"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm font-mono"
        />
        <input
          type="password"
          required
          value={newPass}
          onChange={(e) => setNewPass(e.target.value)}
          placeholder="New Password"
          className="w-full min-h-[48px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
        />
        {error && <p className="text-xs text-rose-500 font-semibold">{error}</p>}
        <button
          type="submit"
          className="w-full min-h-[48px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Update Password
        </button>
      </form>
    </div>
  );
};

export const LegalPolicyPage: React.FC = () => {
  const { routeParam, currentUser, settings, updateSetting, acceptLegalConsent, goBack } = useVerve();
  const [tab, setTab] = useState<'privacy' | 'terms'>(routeParam === 'terms' ? 'terms' : 'privacy');
  const [marketingOptIn, setMarketingOptIn] = useState(currentUser?.marketingOptIn ?? false);

  const sections = tab === 'privacy' ? LEGAL_POLICIES.privacySections : LEGAL_POLICIES.termsSections;

  return (
    <div className="max-w-3xl mx-auto space-y-6">
      <button
        type="button"
        onClick={goBack}
        className="min-h-[44px] inline-flex items-center gap-2 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted"
      >
        <ArrowLeft className="w-4 h-4" />
        Back
      </button>

      <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            {tab === 'privacy' ? (
              <ShieldCheck className="w-6 h-6 text-alabaster-primary dark:text-obsidian-primary" />
            ) : (
              <Gavel className="w-6 h-6 text-alabaster-primary dark:text-obsidian-primary" />
            )}
            <h1 className="text-2xl font-extrabold">Legal &amp; Consent Center</h1>
          </div>
          <span className="px-3 py-1 rounded-full text-xs font-mono font-bold bg-emerald-500/15 text-emerald-500">
            v{LEGAL_POLICIES.termsVersion}
          </span>
        </div>
        <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
          Effective {LEGAL_POLICIES.effectiveDate} • Applies to Customer shopping, Stripe &amp; Mobile Money checkouts, and Merchant Storefronts.
        </p>
        {currentUser && (
          <div className="flex items-center gap-2 p-3 rounded-xl bg-emerald-500/12 text-emerald-500 text-xs font-semibold">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>
              Accepted v{currentUser.acceptedTermsVersion} on{' '}
              {new Date(currentUser.consentAcceptedAt).toLocaleDateString()}
            </span>
          </div>
        )}
      </div>

      {/* Segmented Tabs */}
      <div className="grid grid-cols-2 gap-2 p-1 rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface">
        <button
          type="button"
          onClick={() => setTab('privacy')}
          className={`min-h-[44px] rounded-xl text-sm font-bold transition-colors ${
            tab === 'privacy'
              ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white'
              : 'text-alabaster-muted dark:text-obsidian-muted'
          }`}
        >
          Privacy Policy
        </button>
        <button
          type="button"
          onClick={() => setTab('terms')}
          className={`min-h-[44px] rounded-xl text-sm font-bold transition-colors ${
            tab === 'terms'
              ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white'
              : 'text-alabaster-muted dark:text-obsidian-muted'
          }`}
        >
          Terms of Service
        </button>
      </div>

      {/* Policy Sections */}
      <div className="space-y-3">
        {sections.map((sec) => (
          <div
            key={sec.title}
            className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-1.5"
          >
            <h2 className="font-bold text-base">{sec.title}</h2>
            <p className="text-sm text-alabaster-muted dark:text-obsidian-muted leading-relaxed">{sec.body}</p>
          </div>
        ))}
      </div>

      {/* Consent Controls */}
      <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
        <h2 className="font-bold text-base">Privacy &amp; Consent Controls</h2>
        <label className="flex items-center justify-between gap-3 cursor-pointer">
          <div>
            <p className="text-sm font-semibold">Personalized Recommendations</p>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              Use browsing &amp; bag affinity to rank drops
            </p>
          </div>
          <input
            type="checkbox"
            checked={settings.personalizedRecommendationsEnabled}
            onChange={(e) => updateSetting('personalizedRecommendationsEnabled', e.target.checked)}
            className="w-5 h-5 accent-obsidian-primary"
          />
        </label>
        <label className="flex items-center justify-between gap-3 cursor-pointer">
          <div>
            <p className="text-sm font-semibold">Member Drop &amp; Offer Emails</p>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              Receive promo codes and limited restock alerts
            </p>
          </div>
          <input
            type="checkbox"
            checked={marketingOptIn}
            onChange={(e) => setMarketingOptIn(e.target.checked)}
            className="w-5 h-5 accent-obsidian-primary"
          />
        </label>

        <button
          type="button"
          onClick={() => acceptLegalConsent(marketingOptIn)}
          className="w-full min-h-[50px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
        >
          Accept Policy &amp; Save Preferences
        </button>
      </div>
    </div>
  );
};
