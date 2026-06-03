/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        slatebg: '#0b101b',
        panel: '#121927',
        panelBorder: '#1f293d',
      },
    },
  },
  plugins: [],
};
