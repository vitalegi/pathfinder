import type { MediaAssetDto, MediaSummaryDto } from '@/types/media'

/** Esito della condivisione: pannello di sistema aperto, file scaricati, pannello chiuso senza scegliere. */
export type ShareOutcome = 'shared' | 'downloaded' | 'cancelled'

/** File da condividere: l'ORIGINAL (JPEG/MP4 convertito), o la PREVIEW se manca. */
function shareAsset(media: MediaSummaryDto): MediaAssetDto | undefined {
  return (
    media.assets.find((a) => a.mediaAssetType === 'ORIGINAL') ??
    media.assets.find((a) => a.mediaAssetType === 'PREVIEW')
  )
}

function extension(path: string): string {
  const name = path.slice(path.lastIndexOf('/') + 1)
  const dot = name.lastIndexOf('.')
  return dot > 0 ? name.slice(dot) : ''
}

/**
 * Nome del file: il nome del sorgente con l'estensione del file convertito (IMG_1.HEIC → IMG_1.jpg),
 * come il download del backend. Con più file la posizione va davanti, così restano in ordine.
 */
export function shareFileName(media: MediaSummaryDto, index: number, total: number): string {
  const asset = shareAsset(media)
  const dot = media.filename.lastIndexOf('.')
  const base = dot > 0 ? media.filename.slice(0, dot) : media.filename
  const name = base + (asset ? extension(asset.storagePath) : '')
  if (total <= 1) return name
  return `${String(index + 1).padStart(String(total).length, '0')}_${name}`
}

/**
 * Scarica in memoria i file dei media, nell'ordine dato. Va fatto prima di aprire il pannello di
 * condivisione: Safari lo apre solo subito dopo un tocco, e un download lungo ne farebbe scadere il permesso.
 */
export async function prepareShareFiles(
  media: MediaSummaryDto[],
  onProgress?: (done: number) => void,
): Promise<File[]> {
  const files: File[] = []
  for (const [index, item] of media.entries()) {
    const asset = shareAsset(item)
    const name = shareFileName(item, index, media.length)
    if (!asset) throw new Error(`File non disponibile: ${name}`)
    const response = await fetch(asset.url)
    if (!response.ok) throw new Error(`Download non riuscito: ${name}`)
    const type = asset.contentType ?? response.headers.get('content-type') ?? ''
    files.push(new File([await response.arrayBuffer()], name, { type }))
    onProgress?.(files.length)
  }
  return files
}

/**
 * Apre il pannello di condivisione di sistema con i file (su iPhone: "Salva immagini", Instagram, …).
 * Dove non si possono condividere file (desktop) li scarica uno per uno.
 */
export async function shareFiles(files: File[]): Promise<ShareOutcome> {
  if (typeof navigator.share === 'function' && navigator.canShare?.({ files })) {
    try {
      await navigator.share({ files })
      return 'shared'
    } catch (e) {
      if (e instanceof DOMException && e.name === 'AbortError') return 'cancelled'
      throw e
    }
  }
  for (const file of files) {
    const url = URL.createObjectURL(file)
    const link = document.createElement('a')
    link.href = url
    link.download = file.name
    link.click()
    // il download parte dal link: l'URL si può liberare subito dopo
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  }
  return 'downloaded'
}
