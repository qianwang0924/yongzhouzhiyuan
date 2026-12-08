import request from '@/config/axios'

export type BlockKind = 'RICH_TEXT' | 'CODE' | 'LINK' | 'FILE'
export interface ChapterBlock {
  kind: BlockKind
  label?: string
  content?: string
  resourceId?: number
  resourceName?: string
  mediaType?: string
}
export interface ChapterNode {
  id: number
  parentId?: number
  title: string
  sortOrder: number
  published: boolean
  completed: boolean
  lastOpenedAt?: number | string
}
export interface ChapterDetail extends ChapterNode {
  version: number
  blocks: ChapterBlock[]
}
export interface ChapterDraft {
  title: string
  parentId?: number
  blocks: ChapterBlock[]
}
export interface ChapterAudience {
  classIds: number[]
  opensAt?: string
  closesAt?: string
}
export interface ChapterProgress {
  userId: number
  name: string
  chapter: string
  version: number
  lastOpenedAt: number | string
  completedAt?: number | string
}
export interface ChapterClassOption { id: number; name: string; offering: string }
const root = '/edu/chapters'
export const listChapters = (courseId: number) => request.get<ChapterNode[]>({ url: root, params: { courseId } })
export const chapterDetail = (courseId: number, id: number) => request.get<ChapterDetail>({
  url: root + '/detail', params: { courseId, id }
})
export const saveChapter = (courseId: number, id: number | undefined, data: ChapterDraft) => request.post<number>({
  url: root, params: { courseId, id }, data
})
export const deleteChapter = (courseId: number, id: number) =>
  request.delete<boolean>({ url: root, params: { courseId, id } })
export const copyChapter = (courseId: number, id: number) =>
  request.post<number>({ url: root + '/copy', params: { courseId, id } })
export const moveChapter = (courseId: number, id: number, targetId: number, placement: 'BEFORE' | 'AFTER' | 'INSIDE') =>
  request.put<boolean>({ url: root + '/move', params: { courseId, id }, data: { targetId, placement } })
export const chapterClasses = (courseId: number, progress = false) =>
  request.get<ChapterClassOption[]>({ url: root + '/classes', params: { courseId, progress } })
export const publishChapter = (courseId: number, id: number, data: ChapterAudience) =>
  request.post<number>({ url: root + '/publish', params: { courseId, id }, data })
export const withdrawChapter = (courseId: number, id: number, classIds: number[]) =>
  request.put<boolean>({ url: root + '/withdraw', params: { courseId, id }, data: { classIds } })
export const chapterProgress = (courseId: number, classId: number, params: PageParam) =>
  request.get<{ list: ChapterProgress[]; total: number }>({ url: root + '/progress', params: { courseId, classId, ...params } })
export const listStudy = (classId: number) =>
  request.get<ChapterNode[]>({ url: root + '/learn', params: { classId } })
export const studyChapter = (classId: number, id: number) =>
  request.get<ChapterDetail>({ url: root + '/learn/detail', params: { classId, id } })
export const recordChapter = (classId: number, id: number, version: number, complete = false) =>
  request.put<boolean>({ url: root + '/learn/record', params: { classId, id, version, complete } })
export const studyFile = (classId: number, id: number, version: number, resourceId: number, preview: boolean) =>
  request.download<Blob>({ url: root + '/learn/file', params: { classId, id, version, resourceId, preview } })
