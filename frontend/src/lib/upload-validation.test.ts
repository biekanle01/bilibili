import { describe, expect, it } from 'vitest'
import {
  VIDEO_DESCRIPTION_MAX_LENGTH,
  VIDEO_TITLE_MAX_LENGTH,
  VIDEO_UPLOAD_MAX_SIZE_BYTES,
  formatFileSize,
  validateUploadForm,
  validateVideoFile,
} from './upload-validation'

const validFile = { name: 'demo.mp4', type: 'video/mp4', size: 1024 }

describe('validateVideoFile', () => {
  it('合法 MP4 通过', () => {
    expect(validateVideoFile(validFile)).toBeNull()
  })

  it('缺少文件时提示选择文件', () => {
    expect(validateVideoFile(null)).toBe('请选择视频文件')
  })

  it('拒绝非 MP4 扩展名', () => {
    expect(validateVideoFile({ ...validFile, name: 'demo.avi' })).toContain('MP4')
    expect(validateVideoFile({ ...validFile, name: 'demo.mp4.exe' })).toContain('MP4')
  })

  it('拒绝错误 MIME 类型', () => {
    expect(validateVideoFile({ ...validFile, type: 'text/plain' })).toContain('video/mp4')
    expect(validateVideoFile({ ...validFile, type: '' })).toContain('video/mp4')
  })

  it('拒绝空文件', () => {
    expect(validateVideoFile({ ...validFile, size: 0 })).toContain('不能为空')
  })

  it('拒绝超过大小限制的文件', () => {
    expect(
      validateVideoFile({ ...validFile, size: VIDEO_UPLOAD_MAX_SIZE_BYTES + 1 }),
    ).toContain('不能超过')
  })
})

describe('validateUploadForm', () => {
  const validForm = { title: '视频标题', description: '视频简介', categoryId: '1' }

  it('合法表单通过', () => {
    expect(validateUploadForm(validForm)).toBeNull()
  })

  it('标题必填并去除首尾空白', () => {
    expect(validateUploadForm({ ...validForm, title: '   ' })).toBe('请填写视频标题')
  })

  it('标题超长拒绝', () => {
    expect(
      validateUploadForm({ ...validForm, title: 'a'.repeat(VIDEO_TITLE_MAX_LENGTH + 1) }),
    ).toContain('不能超过')
  })

  it('简介超长拒绝', () => {
    expect(
      validateUploadForm({
        ...validForm,
        description: 'a'.repeat(VIDEO_DESCRIPTION_MAX_LENGTH + 1),
      }),
    ).toContain('不能超过')
  })

  it('分类必填且必须为正整数', () => {
    expect(validateUploadForm({ ...validForm, categoryId: '' })).toBe('请选择视频分类')
    expect(validateUploadForm({ ...validForm, categoryId: '0' })).toBe('请选择视频分类')
  })
})

describe('formatFileSize', () => {
  it('按单位格式化', () => {
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(1536)).toBe('1.5 KB')
    expect(formatFileSize(5 * 1024 * 1024)).toBe('5.0 MB')
    expect(formatFileSize(-1)).toBe('0 B')
  })
})
