import request from '@/config/axios'

export interface ResourceEntry {
  id: number
  parentId?: number
  folder: boolean
  name: string
  mediaType?: string
  sizeBytes?: number
  updateTime?: number | string
}

export interface ResourceListing {
  editable: boolean
  folders: ResourceEntry[]
  entries: { list: ResourceEntry[]; total: number }
}

const root = '/edu/resources'
export const getResources = (courseId: number | undefined, filter: PageParam & { folderId?: number; keyword?: string }) =>
  request.get<ResourceListing>({ url: root, params: { courseId, ...filter } })
export const createResourceFolder = (courseId: number | undefined, name: string, parentId?: number) =>
  request.post<ResourceEntry>({ url: root + '/folders', params: { courseId }, data: { name, parentId } })
export const renameResource = (courseId: number | undefined, id: number, name: string) =>
  request.put<ResourceEntry>({ url: root + '/rename', params: { courseId, id }, data: { name } })
export const moveResources = (courseId: number | undefined, ids: number[], parentId?: number) =>
  request.put<boolean>({ url: root + '/move', params: { courseId }, data: { ids, parentId } })
export const deleteResources = (courseId: number | undefined, ids: number[]) =>
  request.delete<boolean>({ url: root, params: { courseId }, data: { ids } })
export const copyResources = (courseId: number, ids: number[], parentId?: number) =>
  request.post<ResourceEntry[]>({ url: root + '/copy', params: { courseId }, data: { ids, parentId } })
export const resourceContent = (courseId: number | undefined, id: number, preview = false) =>
  request.download<Blob>({ url: root + '/content', params: { courseId, id, preview }, requestKey: root + '/content/' + id })
export const uploadResources = async (courseId: number | undefined, files: File[], parentId?: number) => {
  const data = new FormData()
  files.forEach(file => data.append('files', file))
  const result = await request.upload<{ data: ResourceEntry[] }>({ url: root + '/upload', params: { courseId, parentId }, data })
  return result.data
}
