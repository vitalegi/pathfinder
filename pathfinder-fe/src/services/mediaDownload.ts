import { api } from '@/api'

interface DownloadLinkResponse {
  url: string
}

export async function downloadMedia(mediaIds: string[]): Promise<void> {
  if (mediaIds.length === 0) return

  const { url } = await api.json<DownloadLinkResponse>('/media/download/link', {
    method: 'POST',
    body: mediaIds,
  })

  window.location.href = url
}
