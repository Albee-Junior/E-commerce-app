import React from 'react';
import { VerveProvider, useVerve } from './context/VerveContext';
import { LayoutShell } from './components/LayoutShell';
import { HomePage } from './pages/HomePage';
import { ExplorePage } from './pages/ExplorePage';
import { ProductDetailPage } from './pages/ProductDetailPage';
import { BagPage, CheckoutPage } from './pages/BagAndCheckoutPages';
import { OrdersPage } from './pages/OrdersPage';
import {
  ForgotPasswordPage,
  LegalPolicyPage,
  LoginPage,
  OtpVerifyPage,
  ResetPasswordPage,
  SignUpPage
} from './pages/AuthAndLegalPages';
import { ProfilePage, SettingsPage, WishlistPage } from './pages/ProfileAndSettingsPages';
import { AdminDashboardPage, MerchantDashboardPage } from './pages/MerchantAndAdminPages';
import { SecurityInboxPage } from './pages/SecurityInboxPage';

const RouteView: React.FC = () => {
  const { route } = useVerve();
  switch (route) {
    case 'home':
      return <HomePage />;
    case 'explore':
      return <ExplorePage />;
    case 'product':
      return <ProductDetailPage />;
    case 'bag':
      return <BagPage />;
    case 'checkout':
      return <CheckoutPage />;
    case 'orders':
      return <OrdersPage />;
    case 'wishlist':
      return <WishlistPage />;
    case 'profile':
      return <ProfilePage />;
    case 'settings':
      return <SettingsPage />;
    case 'legal':
      return <LegalPolicyPage />;
    case 'merchant':
      return <MerchantDashboardPage />;
    case 'admin':
      return <AdminDashboardPage />;
    case 'security-inbox':
      return <SecurityInboxPage />;
    case 'otp-verify':
      return <OtpVerifyPage />;
    case 'login':
      return <LoginPage />;
    case 'signup':
      return <SignUpPage />;
    case 'forgot-password':
      return <ForgotPasswordPage />;
    case 'reset-password':
      return <ResetPasswordPage />;
  }
};

export function App() {
  return (
    <VerveProvider>
      <LayoutShell>
        <RouteView />
      </LayoutShell>
    </VerveProvider>
  );
}

export default App;
