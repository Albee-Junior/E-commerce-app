import React from 'react';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { StripeProvider } from '@stripe/stripe-react-native';
import { View, Text, StyleSheet } from 'react-native';
import { VerveThemes } from '../theme/theme';
import { CheckoutScreen, OrderTrackingScreen } from '../screens/CheckoutAndTracking';

const Stack = createNativeStackNavigator();

const StubScreen = ({ title }: { title: string }) => (
  <View style={styles.screen}>
    <Text style={styles.title}>{title}</Text>
  </View>
);

export default function AppNavigator() {
  return (
    <StripeProvider publishableKey={process.env.EXPO_PUBLIC_STRIPE_PUBLISHABLE_KEY || 'pk_test_placeholder'}>
      <NavigationContainer>
        <Stack.Navigator screenOptions={{ headerStyle: { backgroundColor: VerveThemes.dark.surface }, headerTintColor: VerveThemes.dark.textPrimary }}>
          <Stack.Screen name="Home">{() => <StubScreen title="Verve Home & Personalized Picks" />}</Stack.Screen>
          <Stack.Screen name="Categories">{() => <StubScreen title="Categories & Filters" />}</Stack.Screen>
          <Stack.Screen name="ProductDetails">{() => <StubScreen title="Product Details" />}</Stack.Screen>
          <Stack.Screen name="Cart">{() => <StubScreen title="Shopping Bag" />}</Stack.Screen>
          <Stack.Screen name="Checkout">{() => <CheckoutScreen totalCents={34900} orderNumber="VRV-88412" onSuccess={() => {}} />}</Stack.Screen>
          <Stack.Screen name="OrderTracking">{() => <OrderTrackingScreen orderNumber="VRV-88412" />}</Stack.Screen>
          <Stack.Screen name="Settings">{() => <StubScreen title="Settings & Dark Mode" />}</Stack.Screen>
          <Stack.Screen name="Profile">{() => <StubScreen title="Profile & Saved Cards" />}</Stack.Screen>
          <Stack.Screen name="Login">{() => <StubScreen title="Sign In" />}</Stack.Screen>
          <Stack.Screen name="SignUp">{() => <StubScreen title="Create Account" />}</Stack.Screen>
          <Stack.Screen name="ForgotPassword">{() => <StubScreen title="Forgot Password" />}</Stack.Screen>
          <Stack.Screen name="PasswordReset">{() => <StubScreen title="Password Reset" />}</Stack.Screen>
        </Stack.Navigator>
      </NavigationContainer>
    </StripeProvider>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: VerveThemes.dark.background, justifyContent: 'center', alignItems: 'center' },
  title: { color: VerveThemes.dark.textPrimary, fontSize: 20, fontWeight: '600' },
});
