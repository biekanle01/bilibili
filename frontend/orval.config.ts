import { defineConfig } from 'orval'

/**
 * Orval 代码生成配置：
 * 后端 SpringDoc 输出 OpenAPI，Orval 生成 TS 类型、Axios 请求函数与 TanStack Query Hooks。
 */
export default defineConfig({
  backend: {
    input: {
      target: process.env.ORVAL_API_URL ?? 'http://localhost:8080/v3/api-docs',
      override: {
        transformer: './src/api/transformer.ts',
      },
    },
    output: {
      target: './src/api/generated',
      schemas: './src/api/generated/model',
      client: 'react-query',
      httpClient: 'axios',
      mode: 'tags-split',
      clean: true,
      override: {
        mutator: {
          path: './src/lib/axios.ts',
          name: 'apiMutator',
        },
      },
    },
  },
})
