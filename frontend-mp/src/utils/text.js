/** 列表摘要：压缩空白并截取前 max 个字符，超出加省略号。完整内容在详情页查看。 */
export function excerpt(text, max = 100) {
  const s = String(text || '').replace(/\s+/g, ' ').trim()
  return s.length > max ? `${s.slice(0, max)}…` : s
}
