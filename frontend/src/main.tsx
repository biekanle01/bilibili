import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider } from 'react-router-dom'
import './index.css'
import { AuthProvider } from '@/contexts/AuthContext'
import NotificationRealtimeProvider from '@/contexts/NotificationRealtimeProvider'
import { queryClient } from '@/lib/query-client'
import { router } from '@/router'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <NotificationRealtimeProvider>
          <RouterProvider router={router} />
        </NotificationRealtimeProvider>
      </AuthProvider>
    </QueryClientProvider>
  </StrictMode>,
)
