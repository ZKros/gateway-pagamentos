import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { ErroDaApi } from './lib/api';
import './index.css';

const cliente = new QueryClient({
  defaultOptions: {
    // Erro 4xx não melhora repetindo.
    queries: { retry: (vezes, erro) => vezes < 2 && !(erro instanceof ErroDaApi && erro.status < 500) },
  },
});

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={cliente}>
      <App />
    </QueryClientProvider>
  </StrictMode>,
);
