import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { startLongTaskObserver } from './state/diagnostics';
import { initTheme } from './state/theme';
import './styles/app.css';

initTheme();
startLongTaskObserver();

const root = document.getElementById('root');
if (!root) throw new Error('Missing #root element');
createRoot(root).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
