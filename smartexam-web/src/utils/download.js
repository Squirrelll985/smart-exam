/**
 * 下载文件流响应（axios responseType=blob）
 * @param {import('axios').AxiosResponse} response
 * @param {string} fallbackName
 */
export async function downloadBlobResponse(response, fallbackName = 'download.xlsx') {
  const data = response.data
  if (!data) return

  // 后端异常时可能返回 JSON
  if (data.type && data.type.indexOf('json') > -1) {
    const text = await data.text()
    try {
      const body = JSON.parse(text)
      throw new Error(body.message || '文件下载失败')
    } catch (e) {
      throw new Error(e.message || '文件下载失败')
    }
  }

  let filename = fallbackName
  const disposition = response.headers && (response.headers['content-disposition'] || response.headers['Content-Disposition'])
  if (disposition) {
    const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
    const normalMatch = /filename="?([^";]+)"?/i.exec(disposition)
    if (utf8Match && utf8Match[1]) {
      filename = decodeURIComponent(utf8Match[1])
    } else if (normalMatch && normalMatch[1]) {
      filename = decodeURIComponent(normalMatch[1].replace(/"/g, ''))
    }
  }

  const url = window.URL.createObjectURL(new Blob([data]))
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}
