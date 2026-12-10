import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  KeyRound,
  Lock,
  Mail,
  ShieldAlert,
  ShieldCheck,
  Smartphone
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { EmailDispatchRecord, EmailEventType } from '../types';

type InboxFilter = 'ALL' | 'ORDERS' | 'AUTH' | 'FRAUD';

const EVENT_BADGE_MAP: Record<EmailEventType, { label: string; style: string }> = {
  SIGNUP: { label: 'Sign Up', style: 'bg-emerald-500/15 text-emerald-500' },
  SIGNIN: { label: 'Sign In', style: 'bg-alabaster-primary/15 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary' },
  OTP: { label: 'OTP Code', style: 'bg-amber-500/15 text-amber-500' },
  ORDER_CONFIRMATION: { label: 'Order', style: 'bg-emerald-500/15 text-emerald-500' },
  ORDER_ARRIVAL: { label: 'Arrival', style: 'bg-cyan-500/15 text-cyan-500' },
  FRAUD_ALERT: { label: 'Fraud Alert', style: 'bg-rose-500/15 text-rose-500' }
};

export const SecurityInboxPage: React.FC = () => {
  const {
    currentUser,
    emails,
    securityEvents,
    deviceFingerprint,
    markEmailRead,
    resolveSecurityEvent,
    lockAccountEmergency,
    requestOwnershipOtp,
    navigate,
    goBack
  } = useVerve();

  const [filter, setFilter] = useState<InboxFilter>('ALL');
  const [selectedEmailId, setSelectedEmailId] = useState<string | null>(emails[0]?.id ?? null);
  const [showRawPlain, setShowRawPlain] = useState(false);

  const visibleEmails = useMemo(() => {
    const owned = emails.filter(
      (e) =>
        !currentUser ||
        currentUser.role === 'ADMIN' ||
        e.recipientEmail.toLowerCase() === currentUser.email.toLowerCase()
    );
    return owned.filter((e) => {
      if (filter === 'ORDERS') return e.eventType === 'ORDER_CONFIRMATION' || e.eventType === 'ORDER_ARRIVAL';
      if (filter === 'AUTH') return e.eventType === 'SIGNUP' || e.eventType === 'SIGNIN' || e.eventType === 'OTP';
      if (filter === 'FRAUD') return e.eventType === 'FRAUD_ALERT';
      return true;
    });
  }, [emails, currentUser, filter]);

  const visibleSecurityEvents = useMemo(
    () =>
      securityEvents.filter(
        (ev) =>
          !currentUser ||
          currentUser.role === 'ADMIN' ||
          ev.email.toLowerCase() === currentUser.email.toLowerCase()
      ),
    [securityEvents, currentUser]
  );

  const activeEmail: EmailDispatchRecord | undefined =
    visibleEmails.find((e) => e.id === selectedEmailId) ?? visibleEmails[0];

  const handleSelectEmail = (email: EmailDispatchRecord) => {
    setSelectedEmailId(email.id);
    if (!email.isRead) markEmailRead(email.id);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <button
            type="button"
            onClick={goBack}
            className="min-h-[44px] inline-flex items-center gap-1.5 text-sm font-semibold text-alabaster-muted dark:text-obsidian-muted"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>
          <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">Security Inbox &amp; Fraud Shield</h1>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Custom Verve emails for sign-up, sign-in, OTP ownership checks, orders, arrivals, and fraud alerts.
          </p>
        </div>

        {currentUser && (
          <div className="flex flex-wrap gap-2">
            {!currentUser.ownershipVerified && (
              <button
                type="button"
                onClick={() => {
                  requestOwnershipOtp(currentUser.email, 'ACCOUNT_OWNERSHIP');
                  navigate('otp-verify', currentUser.email);
                }}
                className="min-h-[44px] px-4 rounded-xl bg-amber-500 text-black text-xs font-bold inline-flex items-center gap-1.5"
              >
                <KeyRound className="w-4 h-4" />
                Verify Ownership OTP
              </button>
            )}
            <button
              type="button"
              disabled={currentUser.accountLocked}
              onClick={lockAccountEmergency}
              className="min-h-[44px] px-4 rounded-xl bg-rose-600/15 text-rose-500 border border-rose-500/30 text-xs font-bold inline-flex items-center gap-1.5 disabled:opacity-40"
            >
              <Lock className="w-4 h-4" />
              {currentUser.accountLocked ? 'Account Locked' : 'Emergency Freeze'}
            </button>
          </div>
        )}
      </div>

      {/* Account Security Posture */}
      {currentUser && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center gap-3">
            {currentUser.ownershipVerified ? (
              <ShieldCheck className="w-8 h-8 text-emerald-500 shrink-0" />
            ) : (
              <ShieldAlert className="w-8 h-8 text-amber-500 shrink-0" />
            )}
            <div>
              <p className="text-xs font-mono uppercase text-alabaster-muted dark:text-obsidian-muted">
                Account Ownership
              </p>
              <p className="font-bold text-sm">
                {currentUser.ownershipVerified ? 'Verified Owner' : 'Pending 6-Digit OTP'}
              </p>
              <p className="text-[11px] text-alabaster-muted dark:text-obsidian-muted">
                Provider: {currentUser.authProvider === 'GOOGLE' ? 'Google OAuth + OTP' : 'Password + OTP'}
              </p>
            </div>
          </div>

          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 space-y-2">
            <div className="flex justify-between text-xs font-bold">
              <span>Fraud Risk Score</span>
              <span
                className={`font-mono ${
                  currentUser.fraudRiskScore >= 70
                    ? 'text-rose-500'
                    : currentUser.fraudRiskScore >= 35
                      ? 'text-amber-500'
                      : 'text-emerald-500'
                }`}
              >
                {currentUser.fraudRiskScore} / 100
              </span>
            </div>
            <div className="h-2 rounded-full bg-alabaster-variant dark:bg-obsidian-variant overflow-hidden">
              <div
                className={`h-full ${
                  currentUser.fraudRiskScore >= 70
                    ? 'bg-rose-500'
                    : currentUser.fraudRiskScore >= 35
                      ? 'bg-amber-500'
                      : 'bg-emerald-500'
                }`}
                style={{ width: `${Math.min(100, Math.max(4, currentUser.fraudRiskScore))}%` }}
              />
            </div>
            <p className="text-[11px] text-alabaster-muted dark:text-obsidian-muted">
              {currentUser.accountLocked ? 'Account frozen — contact Admin to unlock' : 'Protected by real-time Fraud Shield'}
            </p>
          </div>

          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex items-center gap-3">
            <Smartphone className="w-7 h-7 text-alabaster-primary dark:text-obsidian-primary shrink-0" />
            <div className="min-w-0">
              <p className="text-xs font-mono uppercase text-alabaster-muted dark:text-obsidian-muted">
                Active Device ID
              </p>
              <p className="font-mono text-xs font-bold truncate">{deviceFingerprint}</p>
              <p className="text-[11px] text-alabaster-muted dark:text-obsidian-muted truncate">
                Trusted: {currentUser.trustedDeviceFingerprint || 'Pending Verification'}
              </p>
            </div>
          </div>
        </div>
      )}

      {/* Filter Tabs */}
      <div className="flex flex-wrap gap-2">
        {(
          [
            { id: 'ALL', label: 'All Mail' },
            { id: 'AUTH', label: 'Sign-In, Sign-Up & OTP' },
            { id: 'ORDERS', label: 'Orders & Arrivals' },
            { id: 'FRAUD', label: 'Fraud Alerts' }
          ] as { id: InboxFilter; label: string }[]
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setFilter(tab.id)}
            className={`min-h-[40px] px-4 rounded-xl text-xs font-bold border transition-colors ${
              filter === tab.id
                ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white border-transparent'
                : 'border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Email Split Pane */}
      <div className="grid grid-cols-1 lg:grid-cols-5 gap-5">
        <div className="lg:col-span-2 space-y-2.5 max-h-[540px] overflow-y-auto pr-1">
          {visibleEmails.length === 0 ? (
            <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline p-8 text-center space-y-2">
              <Mail className="w-8 h-8 mx-auto text-alabaster-muted dark:text-obsidian-muted" />
              <p className="text-sm font-bold">No emails in this filter</p>
            </div>
          ) : (
            visibleEmails.map((em) => {
              const badge = EVENT_BADGE_MAP[em.eventType];
              const isSelected = activeEmail?.id === em.id;
              return (
                <button
                  key={em.id}
                  type="button"
                  onClick={() => handleSelectEmail(em)}
                  className={`w-full text-left rounded-2xl border p-4 space-y-1.5 transition-colors ${
                    isSelected
                      ? 'border-alabaster-primary dark:border-obsidian-primary bg-alabaster-primary/8 dark:bg-obsidian-primary/12'
                      : 'border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${badge.style}`}>
                      {badge.label}
                    </span>
                    {!em.isRead && (
                      <span className="w-2 h-2 rounded-full bg-alabaster-primary dark:bg-obsidian-primary" />
                    )}
                  </div>
                  <p className="font-bold text-sm truncate">{em.subject}</p>
                  <p className="text-xs text-alabaster-muted dark:text-obsidian-muted line-clamp-2">
                    {em.previewText}
                  </p>
                  <p className="text-[10px] font-mono text-alabaster-muted dark:text-obsidian-muted">
                    To: {em.recipientEmail} • {new Date(em.createdAt).toLocaleTimeString()}
                  </p>
                </button>
              );
            })
          )}
        </div>

        <div className="lg:col-span-3">
          {activeEmail ? (
            <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-alabaster-outline dark:border-obsidian-outline">
                <div>
                  <span
                    className={`inline-block px-2.5 py-0.5 rounded-full text-[11px] font-bold mb-1.5 ${
                      EVENT_BADGE_MAP[activeEmail.eventType].style
                    }`}
                  >
                    {EVENT_BADGE_MAP[activeEmail.eventType].label}
                  </span>
                  <h2 className="text-lg font-extrabold">{activeEmail.subject}</h2>
                  <p className="text-xs font-mono text-alabaster-muted dark:text-obsidian-muted">
                    From: security@verve.shop • To: {activeEmail.recipientEmail}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setShowRawPlain((v) => !v)}
                  className="min-h-[36px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold"
                >
                  {showRawPlain ? 'Card View' : 'Plain Text'}
                </button>
              </div>

              {showRawPlain ? (
                <pre className="p-4 rounded-2xl bg-alabaster-variant dark:bg-obsidian-variant text-xs font-mono whitespace-pre-wrap overflow-x-auto">
                  {activeEmail.bodyPlain}
                </pre>
              ) : (
                <div className="space-y-4">
                  <div className="space-y-1.5">
                    <h3 className="text-xl font-extrabold">{activeEmail.headline}</h3>
                    <p className="text-sm font-semibold">{activeEmail.greeting}</p>
                    <p className="text-sm text-alabaster-muted dark:text-obsidian-muted leading-relaxed">
                      {activeEmail.summary}
                    </p>
                  </div>

                  {activeEmail.highlightLabel && activeEmail.highlightValue && (
                    <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-variant/70 dark:bg-obsidian-variant/70 p-4 text-center">
                      <p className="text-[11px] font-mono uppercase tracking-widest text-alabaster-muted dark:text-obsidian-muted">
                        {activeEmail.highlightLabel}
                      </p>
                      <p className="text-2xl font-mono font-extrabold tracking-widest mt-1">
                        {activeEmail.highlightValue}
                      </p>
                    </div>
                  )}

                  {activeEmail.metaRows.length > 0 && (
                    <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline divide-y divide-alabaster-outline dark:divide-obsidian-outline">
                      {activeEmail.metaRows.map((row) => (
                        <div key={row.label} className="px-4 py-2.5 flex justify-between gap-3 text-xs">
                          <span className="text-alabaster-muted dark:text-obsidian-muted">{row.label}</span>
                          <span className="font-semibold text-right">{row.value}</span>
                        </div>
                      ))}
                    </div>
                  )}

                  {activeEmail.orderNumber && (
                    <button
                      type="button"
                      onClick={() => navigate('orders', activeEmail.orderNumber)}
                      className="min-h-[44px] px-4 rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold"
                    >
                      Open Order {activeEmail.orderNumber}
                    </button>
                  )}
                </div>
              )}
            </div>
          ) : (
            <div className="rounded-3xl border border-alabaster-outline dark:border-obsidian-outline p-12 text-center text-sm text-alabaster-muted dark:text-obsidian-muted">
              Select a notification to read its verified Verve dispatch details.
            </div>
          )}
        </div>
      </div>

      {/* Fraud & Security Timeline */}
      <section className="space-y-3">
        <h2 className="text-lg font-extrabold flex items-center gap-2">
          <AlertTriangle className="w-5 h-5 text-amber-500" />
          Fraud Detection &amp; Activity Log ({visibleSecurityEvents.length})
        </h2>
        <div className="space-y-2.5">
          {visibleSecurityEvents.map((ev) => (
            <div
              key={ev.id}
              className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-4 flex flex-wrap items-center justify-between gap-3"
            >
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      ev.severity === 'CRITICAL' || ev.severity === 'HIGH'
                        ? 'bg-rose-500/15 text-rose-500'
                        : ev.severity === 'MEDIUM'
                          ? 'bg-amber-500/15 text-amber-500'
                          : 'bg-emerald-500/15 text-emerald-500'
                    }`}
                  >
                    {ev.severity} • RISK {ev.riskScore}
                  </span>
                  <span className="font-mono text-xs font-bold">{ev.eventType}</span>
                </div>
                <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">{ev.description}</p>
                <p className="text-[10px] font-mono text-alabaster-muted dark:text-obsidian-muted">
                  {ev.email} • Device: {ev.deviceFingerprint} • {new Date(ev.createdAt).toLocaleString()}
                </p>
              </div>
              {ev.resolved ? (
                <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-500">
                  <CheckCircle2 className="w-4 h-4" />
                  Resolved
                </span>
              ) : (
                <button
                  type="button"
                  onClick={() => resolveSecurityEvent(ev.id)}
                  className="min-h-[38px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold"
                >
                  Mark Reviewed
                </button>
              )}
            </div>
          ))}
        </div>
      </section>
    </div>
  );
};
