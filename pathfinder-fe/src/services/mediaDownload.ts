import { apiFetchJson } from '@/apiClient'

interface DownloadLinkResponse {
  url: string
}

export async function downloadMedia(mediaIds: string[]): Promise<void> {
  if (mediaIds.length === 0) return

  const { url } = await apiFetchJson<DownloadLinkResponse>('/api/media/download/link', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(mediaIds),
  })

  window.location.href = url
}
