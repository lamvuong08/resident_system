export type AdminChatAction = {
  label: string
  format: 'XLSX' | 'CSV'
  token: string
  filename: string
}

export type AdminChatMessage = {
  id: string
  role: 'user' | 'assistant'
  content: string
  actions?: AdminChatAction[]
  status?: 'sent' | 'error'
  error?: string
}
