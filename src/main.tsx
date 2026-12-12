import { createRoot } from 'react-dom/client';
import { native, portable } from './model';
import { init } from './runtime';
import './style.css';
import { App } from './ui';
createRoot(document.getElementById('root')!).render(<App />);
void init();
if (!native && !portable && 'serviceWorker' in navigator)
  window.addEventListener('load', () => navigator.serviceWorker.register('./sw.js').catch(() => {}));
