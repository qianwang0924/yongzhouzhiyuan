import request from '@/config/axios'

export type CourseView = 'ALL' | 'MINE' | 'OWNER' | 'TEAM' | 'FAVORITE'
export type CourseAction = 'query' | 'edit' | 'copy' | 'archive' | 'team' | 'favorite'
export type CourseIdentity = 'CONTRIBUTOR' | 'INSTRUCTOR' | 'ASSISTANT'

export interface CourseForm {
  collegeId?: number
  majorId?: number
  code?: string
  name: string
  ownerId?: number
  description?: string
  category?: string
  credits?: number
  hours?: number
  tags?: string
}

export interface Course extends CourseForm {
  code: string
  id: number
  collegeId: number
  ownerId: number
  ownerName: string
  collegeName: string
  majorName?: string
  coverUrl?: string
  status: number
  favorite: boolean
  actions: string[]
}
export interface CourseFilter extends PageParam {
  keyword?: string
  category?: string
  collegeId?: number
  majorId?: number
  status?: number
  view?: CourseView
}
export interface CourseMember {
  userId: number
  name: string
  identity: CourseIdentity | 'OWNER'
}

const root = '/edu/courses'
export const getCourses = (params: CourseFilter) =>
  request.get<{ list: Course[]; total: number }>({ url: `${root}/page`, params })
export const getCourseFilters = (collegeId?: number) =>
  request.get<{ colleges: Record<string, string>; majors: Record<string, string> }>({
    url: `${root}/filters`, params: { collegeId }
  })
export const getCourse = (id: number) =>
  request.get<Course>({ url: `${root}/get`, params: { id } })
export const getCourseTeam = (id: number) =>
  request.get<CourseMember[]>({ url: `${root}/team`, params: { id } })
export const getCourseOptions = (id?: number, collegeId?: number) =>
  request.get<{ colleges: Record<string, string>; majors: Record<string, string> }>({
    url: `${root}/options`, params: { id, collegeId }
  })
export const getCourseAccounts = (id?: number, collegeId?: number, keyword?: string) =>
  request.get<Record<string, string>>({ url: `${root}/accounts`, params: { id, collegeId, keyword } })
export const saveCourse = (data: CourseForm, id?: number) => id === undefined
  ? request.post<number>({ url: root, data })
  : request.put<boolean>({ url: root, data, params: { id } })
export const copyCourse = (id: number, data: Pick<CourseForm, 'name' | 'ownerId'>) =>
  request.post<number>({ url: `${root}/copy`, params: { id }, data })
export const updateCourseState = (id: number, status: number) =>
  request.put<boolean>({ url: `${root}/state`, params: { id, status } })
export const saveCourseMember = (id: number, userId: number, identity: CourseIdentity) =>
  request.put<boolean>({ url: `${root}/team`, params: { id }, data: { userId, identity } })
export const removeCourseMember = (id: number, userId: number) =>
  request.delete<boolean>({ url: `${root}/team`, params: { id, userId } })
export const transferCourse = (id: number, userId: number) =>
  request.put<boolean>({ url: `${root}/owner`, params: { id, userId } })
export const saveCourseFavorite = (id: number, favorite: boolean) =>
  request.put<boolean>({ url: `${root}/favorite`, params: { id, favorite } })
export const uploadCourseCover = async (id: number, file: File) => {
  const data = new FormData()
  data.append('file', file)
  const response = await request.upload<{ data: string }>({ url: `${root}/cover`, params: { id }, data })
  return response.data
}
