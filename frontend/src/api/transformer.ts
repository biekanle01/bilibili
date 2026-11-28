/**
 * Orval 输入转换器：
 * 1. 后端所有接口的 200 响应均为 ApiResponse<T>（code/message/data）。
 *    Axios 响应拦截器在运行时已解包 data，因此生成阶段也要把 schema 解包为 T，
 *    保证生成的 TS 类型与实际返回值一致。
 * 2. 后端接口基础路径为 /api，由 Axios 实例的 baseURL 统一添加，
 *    因此生成前去掉路径中的 /api 前缀，避免出现 /api/api/videos。
 */
export default function transformer(spec: any): any {
  const schemas = spec?.components?.schemas ?? {}
  const paths = spec?.paths ?? {}

  const deref = (schema: any): any => {
    if (schema && typeof schema.$ref === 'string') {
      const name = schema.$ref.split('/').pop()
      return deref(schemas[name])
    }
    return schema
  }

  const unwrap = (schema: any): any => {
    const resolved = deref(schema)
    if (resolved?.properties && 'code' in resolved.properties && 'data' in resolved.properties) {
      return unwrap(resolved.properties.data)
    }
    return schema
  }

  const normalizedPaths: Record<string, any> = {}
  for (const [path, pathItem] of Object.entries<any>(paths)) {
    for (const operation of Object.values<any>(pathItem)) {
      const content = operation?.responses?.['200']?.content
      if (!content) continue
      for (const media of Object.values<any>(content)) {
        media.schema = unwrap(media.schema)
      }
    }
    const normalized = path.startsWith('/api/') ? path.slice('/api'.length) : path
    normalizedPaths[normalized] = pathItem
  }

  return { ...spec, paths: normalizedPaths }
}
