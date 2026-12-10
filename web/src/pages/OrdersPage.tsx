import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  CircleDot,
  Copy,
  MessageSquare,
  Package,
  Receipt,
  RefreshCw,
  RotateCcw,
  Send,
  Share2,
  X
} from 'lucide-react';
import { useVerve } from '../context/VerveContext';
import { formatMoney } from '../data/seedData';

export const OrdersPage: React.FC = () => {
  const {
    orders,
    messages,
    routeParam,
    advanceShipmentStage,
    sendSupportMessage,
    reorderOrder,
    settings,
    showToast
  } = useVerve();

  const [selectedOrderNum, setSelectedOrderNum] = useState(routeParam ?? orders[0]?.orderNumber ?? '');
  const [chatInput, setChatInput] = useState('');
  const [showReceipt, setShowReceipt] = useState(false);

  useEffect(() => {
    if (routeParam) setSelectedOrderNum(routeParam);
  }, [routeParam]);

  const activeOrder = orders.find((o) => o.orderNumber === selectedOrderNum) ?? orders[0];
  const orderMessages = messages.filter((m) => m.orderNumber === activeOrder?.orderNumber);

  if (!activeOrder) {
    return (
      <div className="py-16 text-center space-y-2">
        <Package className="w-10 h-10 mx-auto text-alabaster-muted dark:text-obsidian-muted" />
        <h1 className="text-xl font-bold">No Orders Yet</h1>
      </div>
    );
  }

  const shareReceipt = async () => {
    const text = [
      'VERVE DIGITAL RECEIPT',
      `Order: ${activeOrder.orderNumber}`,
      `Items: ${activeOrder.itemsSummary}`,
      `Payment: ${activeOrder.paymentBrand} (•••• ${activeOrder.paymentLast4})`,
      `Ref: ${activeOrder.stripePaymentIntentId}`,
      `Total: ${formatMoney(activeOrder.totalAmount, settings.currency)}`,
      `Status: ${activeOrder.approvalStatus} / ${activeOrder.status}`
    ].join('\n');

    if (navigator.share) {
      await navigator.share({ title: `Verve Receipt ${activeOrder.orderNumber}`, text }).catch(() => null);
    } else if (navigator.clipboard) {
      await navigator.clipboard.writeText(text);
      showToast('Digital receipt copied to clipboard');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight">Order Tracking Dashboard</h1>
          <p className="text-sm text-alabaster-muted dark:text-obsidian-muted">
            Real-time fulfillment milestones, digital receipts, and live concierge chat.
          </p>
        </div>

        <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-mono font-semibold bg-emerald-500/12 text-emerald-500 border border-emerald-500/30">
          <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
          Telemetry Live
        </span>
      </div>

      {/* Order Selector Pills */}
      <div className="flex gap-2 overflow-x-auto no-scrollbar pb-1">
        {orders.map((ord) => {
          const active = ord.orderNumber === activeOrder.orderNumber;
          return (
            <button
              key={ord.orderNumber}
              type="button"
              onClick={() => setSelectedOrderNum(ord.orderNumber)}
              className={`shrink-0 min-h-[42px] px-4 rounded-xl font-mono text-xs font-bold border transition-colors ${
                active
                  ? 'bg-alabaster-primary dark:bg-obsidian-primary text-white border-transparent'
                  : 'bg-alabaster-surface dark:bg-obsidian-surface border-alabaster-outline dark:border-obsidian-outline'
              }`}
            >
              {ord.orderNumber}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Main Order Card & Timeline */}
        <div className="lg:col-span-2 space-y-5">
          <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 space-y-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-mono font-extrabold text-lg">{activeOrder.orderNumber}</span>
                  <span
                    className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold ${
                      activeOrder.approvalStatus === 'APPROVED'
                        ? 'bg-emerald-500/15 text-emerald-500'
                        : activeOrder.approvalStatus === 'REFUNDED'
                          ? 'bg-rose-500/15 text-rose-500'
                          : 'bg-amber-500/15 text-amber-500'
                    }`}
                  >
                    {activeOrder.approvalStatus}
                  </span>
                  <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-alabaster-primary/15 dark:bg-obsidian-primary/15 text-alabaster-primary dark:text-obsidian-primary">
                    {activeOrder.status}
                  </span>
                </div>
                <p className="text-sm font-medium mt-1">{activeOrder.itemsSummary}</p>
                <p className="text-xs text-alabaster-muted dark:text-obsidian-muted mt-0.5">
                  {activeOrder.paymentBrand} •••• {activeOrder.paymentLast4} • ETA: {activeOrder.estimatedDelivery}
                </p>
              </div>
              <span className="text-xl font-extrabold">
                {formatMoney(activeOrder.totalAmount, settings.currency)}
              </span>
            </div>

            <div className="flex flex-wrap gap-2.5 pt-1">
              <button
                type="button"
                onClick={() => {
                  const msg = advanceShipmentStage(activeOrder.orderNumber);
                  if (msg) showToast(msg);
                }}
                className="min-h-[42px] px-4 rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-xs font-bold inline-flex items-center gap-1.5"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Sync Update
              </button>
              <button
                type="button"
                onClick={() => setShowReceipt(true)}
                className="min-h-[42px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold inline-flex items-center gap-1.5"
              >
                <Receipt className="w-3.5 h-3.5" />
                Receipt
              </button>
              <button
                type="button"
                onClick={() => reorderOrder(activeOrder)}
                className="min-h-[42px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-xs font-bold inline-flex items-center gap-1.5"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Reorder
              </button>
            </div>

            {/* 5-Stage Timeline */}
            <div className="pt-4 border-t border-alabaster-outline dark:border-obsidian-outline space-y-4">
              {activeOrder.timeline.map((ev) => (
                <div key={ev.id} className="flex gap-3">
                  <div className="mt-0.5">
                    {ev.isCompleted ? (
                      <CheckCircle2 className="w-5 h-5 text-emerald-500" />
                    ) : (
                      <CircleDot className="w-5 h-5 text-alabaster-muted dark:text-obsidian-muted opacity-50" />
                    )}
                  </div>
                  <div className="flex-1">
                    <div className="flex items-center justify-between gap-2">
                      <p className={`text-sm font-bold ${ev.isCompleted ? '' : 'opacity-60'}`}>{ev.title}</p>
                      <span className="text-[11px] font-mono text-alabaster-muted dark:text-obsidian-muted">
                        {ev.location}
                      </span>
                    </div>
                    <p className="text-xs text-alabaster-muted dark:text-obsidian-muted">{ev.description}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Live Concierge Support Chat */}
        <div className="rounded-2xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-5 flex flex-col h-[460px]">
          <div className="flex items-center gap-2 pb-3 border-b border-alabaster-outline dark:border-obsidian-outline">
            <MessageSquare className="w-4 h-4 text-alabaster-primary dark:text-obsidian-primary" />
            <h2 className="font-bold text-sm">Fulfillment Concierge Chat</h2>
          </div>

          <div className="flex-1 overflow-y-auto py-3 space-y-2.5">
            {orderMessages.map((msg) => (
              <div
                key={msg.id}
                className={`p-3 rounded-2xl text-xs leading-relaxed max-w-[88%] ${
                  msg.sender === 'USER'
                    ? 'ml-auto bg-alabaster-primary dark:bg-obsidian-primary text-white'
                    : msg.sender === 'SYSTEM'
                      ? 'mx-auto text-center bg-alabaster-variant dark:bg-obsidian-variant font-mono'
                      : 'bg-alabaster-variant dark:bg-obsidian-variant'
                }`}
              >
                {msg.message}
              </div>
            ))}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              sendSupportMessage(activeOrder.orderNumber, chatInput);
              setChatInput('');
            }}
            className="pt-3 border-t border-alabaster-outline dark:border-obsidian-outline flex gap-2"
          >
            <input
              type="text"
              value={chatInput}
              onChange={(e) => setChatInput(e.target.value)}
              placeholder="Ask about delivery, refund, address..."
              className="flex-1 min-h-[44px] px-3 rounded-xl border border-alabaster-outline dark:border-obsidian-outline bg-transparent text-xs focus:outline-none"
            />
            <button
              type="submit"
              aria-label="Send message"
              className="w-11 h-11 rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white flex items-center justify-center"
            >
              <Send className="w-4 h-4" />
            </button>
          </form>
        </div>
      </div>

      {/* Digital Receipt Modal */}
      {showReceipt && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-3xl border border-alabaster-outline dark:border-obsidian-outline bg-alabaster-surface dark:bg-obsidian-surface p-6 space-y-4 shadow-editorial">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Receipt className="w-5 h-5 text-alabaster-primary dark:text-obsidian-primary" />
                <h3 className="font-extrabold text-lg">Digital Receipt</h3>
              </div>
              <button
                type="button"
                onClick={() => setShowReceipt(false)}
                aria-label="Close receipt"
                className="p-2 rounded-xl hover:bg-alabaster-variant dark:hover:bg-obsidian-variant"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="space-y-2 text-sm border-y border-alabaster-outline dark:border-obsidian-outline py-4">
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Order Number</span>
                <span className="font-mono font-bold">{activeOrder.orderNumber}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Payment Method</span>
                <span className="font-semibold">
                  {activeOrder.paymentBrand} •••• {activeOrder.paymentLast4}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Gateway Ref</span>
                <span className="font-mono text-xs">{activeOrder.stripePaymentIntentId}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-alabaster-muted dark:text-obsidian-muted">Items</span>
                <span className="text-right max-w-[60%]">{activeOrder.itemsSummary}</span>
              </div>
              <div className="flex justify-between font-extrabold text-base pt-2">
                <span>Total Paid</span>
                <span>{formatMoney(activeOrder.totalAmount, settings.currency)}</span>
              </div>
            </div>

            <div className="flex gap-2.5">
              <button
                type="button"
                onClick={shareReceipt}
                className="flex-1 min-h-[46px] rounded-xl bg-alabaster-primary dark:bg-obsidian-primary text-white text-sm font-bold inline-flex items-center justify-center gap-2"
              >
                {typeof navigator !== 'undefined' && 'share' in navigator ? (
                  <Share2 className="w-4 h-4" />
                ) : (
                  <Copy className="w-4 h-4" />
                )}
                Share Receipt
              </button>
              <button
                type="button"
                onClick={() => setShowReceipt(false)}
                className="min-h-[46px] px-4 rounded-xl border border-alabaster-outline dark:border-obsidian-outline text-sm font-semibold"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
