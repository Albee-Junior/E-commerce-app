import React, { useState } from 'react';
import {
  ArrowLeft,
  CheckCircle2,
  Gavel,
  KeyRound,
  Mail,
  ShieldCheck,
  Store
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { LEGAL_POLICIES } from '../data/seedData';
import { sha256Hex } from '../lib/securityEngine';

const GoogleLogoSvg: React.FC = () => (
  <svg viewBox="0 0 24 24" className="w-5 h-5 shrink-0" aria-hidden="true">
    <path
      fill="#4285F4"
      d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17Z"
    />
    <path
      fill="#34A853"
      d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24Z"
    />
    <path
      fill="#FBBC05"
      d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14Z"
    />
    <path
      fill="#EA4335"
      d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96Z"
    />
  </svg>
);

const GoogleAuthModal: React.FC<{
  mode: 'LOGIN' | 'SIGNUP';
  onClose: () => void;
  onSubmit: (payload: {
    email: string;
    fullName: string;
    googleSubjectId: string;
    emailVerified: boolean;
  }) => void;
}> = ({ mode, onClose, onSubmit }) => {
  const [googleEmail, setGoogleEmail] = useState('');
  const [googleName, setGoogleName] = useState('');
  const [verifiedEmail, setVerifiedEmail] = useState(true);

  const handleConfirm = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = googleEmail.trim().toLowerCase();
    if (!clean.includes('@')) return;
    onSubmit({
      email: clean,
      fullName: googleName.trim() || clean.split('@')[0],
      googleSubjectId: `google_${sha256Hex(clean).slice(0, 18)}`,
      emailVerified: verifiedEmail
    });
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/65 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-md rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4 shadow-editorial">
        <div className="flex items-center gap-3">
          <GoogleLogoSvg />
          <div>
            <h2 className="text-lg font-extrabold">
              {mode === 'SIGNUP' ? 'Google Sign-Up & Ownership Check' : 'Continue with Google'}
            </h2>
            <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">
              Verifies Google account subject ID + sends a 6-digit ownership OTP to your inbox.
            </p>
          </div>
        </div>

        <form onSubmit={handleConfirm} className="space-y-3">
          <input
            type="email"
            required
            value={googleEmail}
            onChange={(e) => setGoogleEmail(e.target.value)}
            placeholder="Google Email (e.g. you@gmail.com)"
            className="w-full min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
          <input
            type="text"
            value={googleName}
            onChange={(e) => setGoogleName(e.target.value)}
            placeholder="Google Profile Name"
            className="w-full min-h-[46px] px-3.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-sm"
          />
          <label className="flex items-center justify-between text-xs p-2.5 rounded-xl border border-alabaster-outline dark:border-obsidian-outline cursor-pointer">
            <span>Google email_verified claim</span>
            <input
              type="checkbox"
              checked={verifiedEmail}
              onChange={(e) => setVerifiedEmail(e.target.checked)}
              className="w-4 h-4 accent-obsidian-primary"
            />
          </label>
          <div className="flex gap-2 pt-1">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 min-h-[46px] rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="flex-1 min-h-[46px] rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold"
            >
              Verify Google Identity
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export const LoginPage: React.FC = () => {
  const { login, authenticateWithGoogle, demoLogin, navigate } = useVerve();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [showGoogleModal, setShowGoogleModal] = useState(false);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const res = login(email, password);
    if (!res.ok) setError(res.error ?? 'Sign in failed');
    else if (res.requiresOtp) navigate('otp-verify', email);
    else navigate('home');
  };

  return (
    <div className="max-w-md mx-auto py-8 space-y-6">
      <div className="space-y-1 text-center">
        <h1 className="text-3xl font-extrabold tracking-tight">Sign in to Verve</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Google Sign-In, OTP ownership checks, and Fraud Shield enabled.
        </p>
      </div>

      <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4">
        <button
          type="button"
          onClick={() => setShowGoogleModal(true)}
          className="w-full min-h-[50px] rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-white text-slate-900 dark:bg-obsidian-elevated dark:text-white font-bold text-sm inline-flex items-center justify-center gap-2.5 hover:border-alabaster-primary"
        >
          <GoogleLogoSvg />
          Continue with Google
        </button>

        <div className="relative flex items-center py-1">
          <div className="flex-grow border-t border-alabaster-outline dark:border-obsidian-outline" />
          <span className="px-3 text-[11px] font-mono uppercase text-alabaster-muted dark:text-obsidian-muted">
            or password
          </span>
          <div className="flex-grow border-t border-alabaster-outline dark:border-obsidian-outline" />
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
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
      </div>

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

      {showGoogleModal && (
        <GoogleAuthModal
          mode="LOGIN"
          onClose={() => setShowGoogleModal(false)}
          onSubmit={(payload) => {
            setShowGoogleModal(false);
            const res = authenticateWithGoogle({ ...payload, acceptedLegal: false });
            if (!res.ok) {
              setError(res.error ?? 'Google sign-in failed');
              if (res.requiresConsent) navigate('signup');
            } else if (res.requiresOtp) {
              navigate('otp-verify', payload.email);
            } else {
              navigate('home');
            }
          }}
        />
      )}
    </div>
  );
};

export const SignUpPage: React.FC = () => {
  const { signUp, authenticateWithGoogle, navigate } = useVerve();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [registerAsMerchant, setRegisterAsMerchant] = useState(false);
  const [storeName, setStoreName] = useState('');
  const [acceptedLegal, setAcceptedLegal] = useState(false);
  const [marketingOptIn, setMarketingOptIn] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showGoogleModal, setShowGoogleModal] = useState(false);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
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
    else if (res.requiresOtp) navigate('otp-verify', email);
    else navigate(registerAsMerchant ? 'merchant' : 'home');
  };

  return (
    <div className="max-w-md mx-auto py-6 space-y-5">
      <div className="space-y-1 text-center">
        <h1 className="text-3xl font-extrabold tracking-tight">Create Your Verve Account</h1>
        <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
          Register with Google or email + OTP ownership verification (+250 bonus loyalty points).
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
          placeholder="Password (min 8 characters)"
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

        <button
          type="button"
          disabled={!acceptedLegal}
          onClick={() => setShowGoogleModal(true)}
          className="w-full min-h-[48px] rounded-2xl border border-alabaster-outline dark:border-obsidian-outline font-bold text-sm inline-flex items-center justify-center gap-2 disabled:opacity-40"
        >
          <GoogleLogoSvg />
          Sign Up with Google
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

      {showGoogleModal && (
        <GoogleAuthModal
          mode="SIGNUP"
          onClose={() => setShowGoogleModal(false)}
          onSubmit={(payload) => {
            setShowGoogleModal(false);
            const res = authenticateWithGoogle({
              ...payload,
              registerAsMerchant,
              storeName,
              acceptedLegal,
              marketingOptIn
            });
            if (!res.ok) setError(res.error ?? 'Google sign-up failed');
            else if (res.requiresOtp) navigate('otp-verify', payload.email);
            else navigate(registerAsMerchant ? 'merchant' : 'home');
          }}
        />
      )}
    </div>
  );
};

export const OtpVerifyPage: React.FC = () => {
  const {
    currentUser,
    routeParam,
    pendingOtpChallenge,
    requestOwnershipOtp,
    verifyOwnershipOtp,
    navigate
  } = useVerve();

  const targetEmail = routeParam || pendingOtpChallenge?.email || currentUser?.email || '';
  const [code, setCode] = useState('');
  const [error, setError] = useState<string | null>(null);

  const handleVerify = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const res = verifyOwnershipOtp(targetEmail, code);
    if (!res.ok) setError(res.error ?? 'Verification failed');
    else navigate('home');
  };

  return (
    <div className="max-w-md mx-auto py-8 space-y-5">
      <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4">
        <div className="w-12 h-12 rounded-2xl bg-alabaster-primary/15 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary flex items-center justify-center">
          <KeyRound className="w-6 h-6" />
        </div>
        <div>
          <h1 className="text-2xl font-extrabold">Confirm Account Ownership</h1>
          <p className="text-xs text-alabaster-muted dark:text-obsidian-muted mt-1">
            We sent a 6-digit security verification code to <strong>{targetEmail}</strong>. Enter it below to unlock trusted access.
          </p>
        </div>

        <form onSubmit={handleVerify} className="space-y-3">
          <input
            type="text"
            inputMode="numeric"
            maxLength={6}
            required
            value={code}
            onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))}
            placeholder="6-digit OTP code"
            className="w-full min-h-[50px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-center font-mono text-xl tracking-[0.4em]"
          />
          {error && <p className="text-xs font-semibold text-rose-500">{error}</p>}
          <button
            type="submit"
            className="w-full min-h-[50px] rounded-2xl bg-alabaster-primary dark:bg-obsidian-primary text-white font-bold"
          >
            Verify Ownership
          </button>
        </form>

        <div className="flex items-center justify-between pt-2 text-xs font-bold">
          <button
            type="button"
            onClick={() => requestOwnershipOtp(targetEmail)}
            className="text-alabaster-primary dark:text-obsidian-primary hover:underline"
          >
            Resend 6-digit Code
          </button>
          <button
            type="button"
            onClick={() => navigate('security-inbox')}
            className="inline-flex items-center gap-1 text-emerald-500 hover:underline"
          >
            <Mail className="w-3.5 h-3.5" />
            Open Security Inbox
          </button>
        </div>
      </div>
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
            <p className="text-xs font-mono">Check Verve Security Inbox for your 6-digit OTP.</p>
            <div className="flex gap-3">
              <button
                type="button"
                onClick={() => navigate('security-inbox')}
                className="text-xs font-bold text-amber-500 hover:underline"
              >
                Open Security Inbox
              </button>
              <button
                type="button"
                onClick={() => navigate('reset-password', email)}
                className="text-xs font-bold text-alabaster-primary dark:text-obsidian-primary hover:underline"
              >
                Enter Code →
              </button>
            </div>
          </div>
        )}
      </form>
    </div>
  );
};

export const ResetPasswordPage: React.FC = () => {
  const { routeParam, resetPassword, navigate } = useVerve();
  const [defaultEmail = ''] = (routeParam ?? '').split('|');
  const [email, setEmail] = useState(defaultEmail);
  const [code, setCode] = useState('');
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
          placeholder="New Password (min 8 chars)"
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
          Effective {LEGAL_POLICIES.effectiveDate} • Applies to Customer shopping, Stripe &amp; Mobile Money checkouts, Google Auth ownership verification, and Merchant Storefronts.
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
