export type TagSource = 'FILE_METADATA' | 'FOLDER_PATH' | 'USER'

export interface TagDto {
  tagId: string
  name: string
  source: TagSource
  values: string[]
}

export interface TagNamespaceDto {
  namespace: string
  tags: TagDto[]
}
