import React, { useEffect, useState } from 'react';
import { View, Text, TouchableOpacity, TextInput, FlatList, StyleSheet } from 'react-native';
import { useStripe } from '@stripe/stripe-react-native';
import { io } from 'socket.io-client';
import { VerveThemes } from '../theme/theme';

const API_URL = process.env.EXPO_PUBLIC_API_URL || 'http://localhost:4000';

export function CheckoutScreen({ totalCents, orderNumber, onSuccess }: { totalCents: number; orderNumber: string; onSuccess: () => void }) {
  const { initPaymentSheet, presentPaymentSheet } = useStripe();
  const [loading, setLoading] = useState(false);

  const handleStripeCheckout = async () => {
    setLoading(true);
    try {
      const res = await fetch(`${API_URL}/api/payments/create-intent`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ amountCents: totalCents, currency: 'usd', orderNumber }),
      });
      const { clientSecret } = await res.json();
      await initPaymentSheet({ merchantDisplayName: 'Verve Flagship', paymentIntentClientSecret: clientSecret });
      const { error } = await presentPaymentSheet();
      if (!error) onSuccess();
    } finally {
      setLoading(false);
    }
  };

  return (
    <View style={styles.container}>
      <Text style={styles.heading}>Express Stripe Checkout</Text>
      <TouchableOpacity style={styles.cta} onPress={handleStripeCheckout} disabled={loading}>
        <Text style={styles.ctaText}>{loading ? 'Processing...' : `Pay $${(totalCents / 100).toFixed(2)}`}</Text>
      </TouchableOpacity>
    </View>
  );
}

export function OrderTrackingScreen({ orderNumber }: { orderNumber: string }) {
  const [messages, setMessages] = useState<Array<{ sender: string; message: string }>>([]);
  const [draft, setDraft] = useState('');
  const [liveStage, setLiveStage] = useState('IN_TRANSIT');

  useEffect(() => {
    const socket = io(API_URL);
    socket.emit('join:order', orderNumber);
    socket.on('tracking:update', (evt) => setLiveStage(evt.stage));
    socket.on('support:message', (msg) => setMessages((prev) => [...prev, msg]));
    return () => {
      socket.disconnect();
    };
  }, [orderNumber]);

  const sendMessage = () => {
    if (!draft.trim()) return;
    const socket = io(API_URL);
    socket.emit('support:message', { orderNumber, sender: 'USER', message: draft.trim() });
    setDraft('');
  };

  return (
    <View style={styles.container}>
      <Text style={styles.heading}>Order {orderNumber} • {liveStage}</Text>
      <FlatList
        data={messages}
        keyExtractor={(_, idx) => String(idx)}
        renderItem={({ item }) => (
          <Text style={styles.msg}>{item.sender}: {item.message}</Text>
        )}
      />
      <TextInput value={draft} onChangeText={setDraft} placeholder="Message Concierge..." style={styles.input} />
      <TouchableOpacity style={styles.cta} onPress={sendMessage}>
        <Text style={styles.ctaText}>Send</Text>
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: VerveThemes.dark.background, padding: 20 },
  heading: { color: VerveThemes.dark.textPrimary, fontSize: 22, fontWeight: '700', marginBottom: 16 },
  cta: { backgroundColor: VerveThemes.dark.primary, padding: 16, borderRadius: 14, alignItems: 'center' },
  ctaText: { color: '#FFFFFF', fontWeight: '600' },
  msg: { color: VerveThemes.dark.textPrimary, marginVertical: 4 },
  input: { backgroundColor: VerveThemes.dark.surfaceVariant, color: VerveThemes.dark.textPrimary, padding: 12, borderRadius: 12, marginVertical: 10 },
});
