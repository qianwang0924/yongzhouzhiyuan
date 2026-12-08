import request from '@/config/axios'

export type TaskStatus = 0 | 1 | 2 | 3
export type TaskOptionKind = 'TERM' | 'COURSE' | 'COLLEGE' | 'UNIT' | 'OFFICE' | 'MAJOR' | 'GRADE' | 'CLASS' | 'TEACHER'
export type TaskDecision = 'submit' | 'approve' | 'return'

export interface TaskOption { id: number; label: string; parentId?: number }
export interface TaskForm {
  semesterId?: number
  standardCourseId?: number
  unitId?: number
  adminClassId?: number
  teacherIds: number[]
  weeklyHours?: number
  plannedHours?: number
  startWeek?: number
  endWeek?: number
  remark?: string
  revision?: number
}
export interface TeachingTask extends TaskForm {
  id: number
  code: string
  status: TaskStatus
  revision: number
  semesterId: number
  standardCourseId: number
  unitId: number
  adminClassId: number
  semesterName: string
  courseName: string
  collegeName: string
  unitName: string
  className: string
  teachers: TaskOption[]
}
export interface TaskFilter extends PageParam {
  semesterId?: number
  collegeId?: number
  officeId?: number
  majorId?: number
  gradeId?: number
  adminClassId?: number
  status?: TaskStatus
  unassigned?: boolean
  keyword?: string
}
export interface TaskEvent {
  action: 'CREATE' | 'EDIT' | 'SUBMIT' | 'APPROVE' | 'RETURN'
  revision: number
  reason?: string
  createTime: number
  snapshot: TeachingTask
}

const url = '/edu/teaching-tasks'
export const listTasks = (params: TaskFilter) =>
  request.get<{ list: TeachingTask[]; total: number }>({ url, params })
export const listTaskOptions = (kind: TaskOptionKind, keyword = '', edit = false, unitId?: number) =>
  request.get<TaskOption[]>({ url: url + '/options', params: { kind, keyword, edit, unitId } })
export const saveTask = (data: TaskForm, id?: number) => request.post<number>({ url, params: { id }, data })
export const advanceTask = (id: number, action: TaskDecision, revision: number, reason?: string) =>
  request.put<boolean>({ url: url + '/' + action, params: { id }, data: { revision, reason } })
export const taskHistory = (id: number, pageNo: number, pageSize: number) =>
  request.get<{ list: TaskEvent[]; total: number }>({ url: url + '/history', params: { id, pageNo, pageSize } })
export const exportTasks = (params: TaskFilter) => request.download<Blob>({ url: url + '/export', params })
