import { QueryClient } from '@tanstack/react-query'

/**
 * 全局 QueryClient：列表默认 60s 内不重复请求，失败重试 1 次。
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 60_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
})
