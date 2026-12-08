import request from '@/config/axios'
import type { ChapterClassOption } from '@/api/edu/chapters'

export interface AnnouncementDraft { title: string; body: string; pinned: boolean }
export interface Announcement extends AnnouncementDraft { id: number; releaseNumber: number; updateTime: number | string }
export interface AnnouncementReceipt { version: number; readers: number; audience: number; publishAt: number | string }
export interface StudentNotice { id: number; title: string; body?: string; pinned: boolean; read: boolean; publishAt: number | string }
type Page<T> = { list: T[]; total: number }
const root = '/edu/announcements'

export const listAnnouncements = (courseId: number, page: PageParam) =>
  request.get<Page<Announcement>>({ url: root, params: { courseId, ...page } })
export const saveAnnouncement = (courseId: number, id: number | undefined, data: AnnouncementDraft) =>
  request.post<number>({ url: root, params: { courseId, id }, data })
export const announcementClasses = (courseId: number, stats: boolean) =>
  request.get<ChapterClassOption[]>({ url: root + '/classes', params: { courseId, stats } })
export const publishAnnouncement = (courseId: number, id: number, classIds: number[], publishAt?: string) =>
  request.post<number>({ url: root + '/publish', params: { courseId, id }, data: { classIds, publishAt } })
export const withdrawAnnouncement = (courseId: number, id: number, classIds: number[]) =>
  request.put<boolean>({ url: root + '/withdraw', params: { courseId, id }, data: { classIds } })
export const announcementStats = (courseId: number, id: number, classId: number) =>
  request.get<AnnouncementReceipt | null>({ url: root + '/stats', params: { courseId, id, classId } })
export const listStudentNotices = (classId: number, page: PageParam) =>
  request.get<Page<StudentNotice>>({ url: root + '/learn', params: { classId, ...page } })
export const readNotice = (classId: number, id: number) =>
  request.put<StudentNotice>({ url: root + '/learn/read', params: { classId, id } })
