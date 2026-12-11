export const buildUserPayload = (userForm, isEdit) => {
  const payload = { ...userForm }

  if (isEdit) {
    const newPassword = payload.newPassword
    if (typeof newPassword === 'string' && newPassword.trim()) {
      payload.password = newPassword
    } else {
      delete payload.password
    }
    delete payload.newPassword
  } else {
    delete payload.newPassword
  }

  payload.enabled = Number(payload.enabled)
  return payload
}
