/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'monospace']
      },
      colors: {
        obsidian: {
          bg: '#0A0D12',
          surface: '#11161F',
          variant: '#1A2230',
          elevated: '#20293A',
          outline: '#293245',
          primary: '#4F7BFF',
          secondary: '#2EE6A6',
          tertiary: '#F5A623',
          text: '#F4F6FA',
          muted: '#98A3B8'
        },
        alabaster: {
          bg: '#FAF9F6',
          surface: '#FFFFFF',
          variant: '#F0EFEA',
          elevated: '#E6E4DD',
          outline: '#DAD8D0',
          primary: '#2952E3',
          secondary: '#0D9E6E',
          tertiary: '#D97706',
          text: '#10141C',
          muted: '#5B6475'
        }
      },
      boxShadow: {
        editorial: '0 12px 36px -12px rgba(10, 13, 18, 0.25)',
        glow: '0 0 32px -8px rgba(79, 123, 255, 0.35)'
      }
    }
  },
  plugins: []
};
