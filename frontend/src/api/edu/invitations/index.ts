import request from '@/config/axios'
import type { Semester } from '@/api/edu/runs'

export interface LearningCourse {
  classId: number
  className: string
  courseName: string
  courseCode: string
  teacherName?: string
  offeringName: string
  semesterName: string
  semesterId: number
  coverUrl?: string
  description?: string
  status: number
  approvalRequired?: boolean
}

export interface Invitation {
  id: number
  expiresAt: string | number
  useLimit: number
  usedCount: number
  approvalRequired: boolean
  status: number
  code?: string
}

export interface Application {
  id: number
  classId: number
  className: string
  courseName: string
  studentName?: string
  status: 0 | 1 | 2
  createTime: string | number
}

export interface InviteForm {
  hours: number
  useLimit: number
  approvalRequired: boolean
}

type Page<T> = { list: T[]; total: number }
const root = '/edu/invitations'
export const listInvitations = (classId: number, page: PageParam) => request.get<Page<Invitation>>({
  url: root + '/page', params: { classId, ...page }
})
export const issueInvitation = (classId: number, data: InviteForm, replaces?: number) => request.post<Invitation>({
  url: root, params: { classId, replaces }, data
})
export const disableInvitation = (classId: number, id: number) => request.put<boolean>({
  url: root + '/disable', params: { classId, id }
})
export const getInviteQueue = (classId: number, page: PageParam) => request.get<Page<Application>>({
  url: root + '/queue', params: { classId, ...page }
})
export const decideInviteApplication = (classId: number, id: number, approve: boolean) => request.put<boolean>({
  url: root + '/decide', params: { classId, id, approve }
})
export const previewInvitation = (code: string) => request.post<LearningCourse>({
  url: root + '/preview', data: { code }
})
export const joinWithInvitation = (code: string) => request.post<'JOINED' | 'PENDING'>({
  url: root + '/join', data: { code }
})
export const listMyApplications = (params: PageParam & { semesterId?: number }) => request.get<Page<Application>>({ url: root + '/mine', params })
export const listLearningSemesters = () => request.get<Semester[]>({ url: root + '/learning/semesters' })
export const listLearningCourses = (params: PageParam & { history?: boolean; semesterId?: number }) =>
  request.get<Page<LearningCourse>>({ url: root + '/learning', params })
export const getLearningCourse = (classId: number) => request.get<LearningCourse>({
  url: root + '/learning/detail', params: { classId }
})
