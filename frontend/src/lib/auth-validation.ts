const USERNAME_PATTERN = /^[A-Za-z][A-Za-z0-9_]{3,19}$/
const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,32}$/

export function validateUsername(value: string): string | null {
  const username = value.trim()
  if (username.length === 0) {
    return '用户名不能为空'
  }
  if (!USERNAME_PATTERN.test(username)) {
    return '用户名需 4–20 位，以字母开头，仅含字母、数字或下划线'
  }
  return null
}

export function validatePassword(value: string): string | null {
  if (value.length === 0) {
    return '密码不能为空'
  }
  if (!PASSWORD_PATTERN.test(value)) {
    return '密码需 8–32 位，且同时包含字母和数字'
  }
  return null
}

export function validateConfirmPassword(password: string, confirmPassword: string): string | null {
  if (confirmPassword.length === 0) {
    return '请再次输入密码'
  }
  if (password !== confirmPassword) {
    return '两次输入的密码不一致'
  }
  return null
}

export function validateNickname(value: string): string | null {
  const nickname = value.trim()
  if (nickname.length === 0) {
    return null
  }
  if (nickname.length > 20) {
    return '昵称长度需为 1–20 个字符'
  }
  return null
}
