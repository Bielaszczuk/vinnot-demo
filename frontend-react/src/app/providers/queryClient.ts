/**
 * Shared QueryClient instance
 *
 * Used by QueryProvider and accessible by other modules that need
 * programmatic access to the query client (e.g., route loaders).
 */

import { QueryClient } from '@tanstack/react-query'
import { shouldRetryQuery } from './queryRetry'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 1000 * 60 * 5, // 5 minutes
      gcTime: 1000 * 60 * 30, // 30 minutes (garbage collection)
      retry: shouldRetryQuery,
      refetchOnWindowFocus: false,
    },
    mutations: {
      retry: 0,
    },
  },
})

