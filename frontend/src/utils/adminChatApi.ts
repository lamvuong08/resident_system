import api from './api'
import type { AdminChatAction } from '../types/adminChat'

export type AdminChatReply = { reply: string; actions: AdminChatAction[] }

export async function sendAdminChat(message: string): Promise<AdminChatReply> {
  const res = await api.post('/admin/chat', { message })
  const reply = typeof res.data?.reply === 'string' ? res.data.reply.trim() : ''
  if (!reply) throw new Error('Trợ lý chưa trả lời được. Vui lòng thử lại.')
  return { reply, actions: Array.isArray(res.data?.actions) ? res.data.actions : [] }
}

/** Tải file ngay khi admin bấm nút đồng ý; server không lưu file. */
export async function downloadAdminExport(action: AdminChatAction): Promise<void> {
  let res
  try {
    res = await api.post(
      '/admin/chat/export',
      { token: action.token, format: action.format },
      { responseType: 'blob' },
    )
  } catch (err) {
    // Với responseType blob, thông báo lỗi của server nằm trong Blob: đọc ra để hiển thị.
    const data = (err as { response?: { data?: unknown } }).response?.data
    if (data instanceof Blob) {
      try {
        const body = JSON.parse(await data.text()) as { message?: string }
        if (body.message) throw new Error(body.message)
      } catch (inner) {
        if (inner instanceof Error && !(inner instanceof SyntaxError)) throw inner
      }
    }
    throw err
  }
  const url = URL.createObjectURL(res.data as Blob)
  const a = document.createElement('a')
  a.href = url
  a.download = action.filename
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
