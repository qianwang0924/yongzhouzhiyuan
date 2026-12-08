import request from '@/config/axios'

export interface OfferingForm {
  semesterId?: number
  ownerId?: number
  code?: string
  name: string
  startsAt: string
  endsAt: string
}

export interface Offering extends OfferingForm {
  code: string
  id: number
  courseId: number
  semesterName: string
  ownerName: string
  status: number
  editable: boolean
  canChangeState: boolean
  canViewClasses: boolean
  canCreateClass: boolean
}

export interface TeachingClassForm {
  code?: string
  name: string
  teacherId?: number
  assistantId?: number
  capacity: number
}
export interface TeachingClass extends TeachingClassForm {
  code: string
  id: number
  offeringId: number
  status: number
  teacherName: string
  assistantName?: string
  studentCount: number
  editable: boolean
  rosterVisible: boolean
  rosterEditable: boolean
  rosterExportable: boolean
  transferable: boolean
  mergeable: boolean
  invitationsVisible: boolean
  invitationsEditable: boolean
  approvable: boolean
}
export interface RosterMember {
  id: number
  studentId: number
  userId: number
  name: string
  studentCode: string
  adminClassName?: string
  joinedAt?: string | number
  joinMethod?: string
  status?: number
}
export interface RosterEvent {
  id: number
  userId: number
  action: 'JOIN' | 'REMOVE' | 'MOVE_IN' | 'MOVE_OUT' | 'MERGE_IN' | 'MERGE_OUT'
  method: string
  createTime: string | number
}
export interface Semester {
  id: number
  name: string
  startsAt: string
  endsAt: string
  currentFlag?: boolean
}
export interface AssignedOffering {
  id: number
  courseId: number
  courseName: string
  coverUrl?: string
  name: string
  startsAt: string | number[]
  endsAt: string | number[]
  status: number
}
export function teachingDate(value: string | number[]) {
  return Array.isArray(value) ? value.map((part, i) => String(part).padStart(i ? 2 : 4, '0')).join('-') : value
}
export interface MyTeachingClass {
  id: number
  courseId: number
  offeringId: number
  semesterId: number
  name: string
  courseName: string
  offeringName: string
  semesterName: string
  capacity: number
  studentCount: number
  status: number
  rosterVisible: boolean
  rosterEditable: boolean
  rosterExportable: boolean
  transferable: boolean
  mergeable: boolean
}
export interface ClassAdjustment {
  id: number
  operation: 'TRANSFER' | 'MERGE'
  sourceName: string
  targetName: string
  movedCount: number
  duplicateCount: number
  reason: string
  createTime: number | string
}
const root = '/edu/runs'
type Page<T> = { list: T[]; total: number }
export const listMyTeachingClasses = (params: PageParam & { semesterId?: number }) =>
  request.get<Page<MyTeachingClass>>({ url: root + '/classes/mine', params })
export const listMyTeachingSemesters = () =>
  request.get<Semester[]>({ url: root + '/classes/mine/semesters' })
export const listAssignedOfferings = (params: PageParam & { semesterId: number }) =>
  request.get<Page<AssignedOffering>>({ url: root + '/offerings/mine', params })
export const listOfferings = (courseId: number, semesterId?: number) =>
  request.get<Offering[]>({ url: root + '/offerings', params: { courseId, semesterId } })
export const listRunSemesters = (courseId: number) => request.get<Semester[]>({ url: root + '/semesters', params: { courseId } })
export const listRunStaff = (courseId: number, offeringId?: number) => request.get<Record<string, string>>({
  url: root + '/staff', params: { courseId, offeringId }
})
export const saveOffering = (courseId: number, data: OfferingForm, id?: number) => request.post<number>({
  url: root + '/offerings', params: { courseId, id }, data
})
export const changeOffering = (id: number, status: number) => request.put<boolean>({
  url: root + '/offerings/state', params: { id, status }
})
export const listTeachingClasses = (offeringId: number) => request.get<TeachingClass[]>({
  url: root + '/classes', params: { offeringId }
})
export const saveTeachingClass = (offeringId: number, data: TeachingClassForm, id?: number) => request.post<number>({
  url: root + '/classes', params: { offeringId, id }, data
})
export const changeTeachingClass = (id: number, status: number) => request.put<boolean>({
  url: root + '/classes/state', params: { id, status }
})
export const getRoster = (classId: number, params: PageParam & { keyword?: string }) => request.get<Page<RosterMember>>({
  url: root + '/members', params: { classId, ...params }
})
export const getRosterHistory = (classId: number) => request.get<RosterEvent[]>({ url: root + '/members/history', params: { classId } })
export const getAdjustmentHistory = (classId: number) => request.get<ClassAdjustment[]>({
  url: root + '/adjustments/history', params: { classId }
})
export const getAdjustmentTargets = (classId: number, merge: boolean) => request.get<Record<string, string>>({
  url: root + '/adjustments/targets', params: { classId, merge }
})
export const adjustClass = (classId: number, merge: boolean, targetClassId: number, reason: string, memberIds?: number[]) =>
  request.post<ClassAdjustment>({
    url: root + '/adjustments/' + (merge ? 'merge' : 'transfer'),
    params: { classId }, data: { targetClassId, reason, memberIds }
  })
export const getRosterSources = (classId: number) => request.get<Record<string, string>>({ url: root + '/members/sources', params: { classId } })
export const getRosterCandidates = (classId: number, params: PageParam & { adminClassId?: number; keyword?: string }) =>
  request.get<Page<RosterMember>>({ url: root + '/members/candidates', params: { classId, ...params } })
export const addRoster = (classId: number, adminClassId: number, studentIds?: number[]) => request.post<number>({
  url: root + '/members', params: { classId }, data: { adminClassId, studentIds }
})
export const removeRoster = (classId: number, ids: number[]) => request.delete<number>({
  url: root + '/members', params: { classId, ids: ids.join(',') }
})
export const exportRoster = (classId: number, keyword?: string) => request.download<Blob>({
  url: root + '/members/export', params: { classId, keyword }
})
