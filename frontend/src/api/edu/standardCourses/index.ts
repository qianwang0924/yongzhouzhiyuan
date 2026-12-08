import request from '@/config/axios'

export interface StandardCourseForm {
  name: string
  category?: string
  credits?: number
  referenceHours?: number
}
export interface StandardCourse extends StandardCourseForm {
  id: number
  code: string
  status: 0 | 1
}
export interface StandardCourseFilter extends PageParam {
  keyword?: string
  status?: 0 | 1
}
const url = '/edu/standard-courses'
export const getStandardCourses = (params: StandardCourseFilter) =>
  request.get<{ list: StandardCourse[]; total: number }>({ url, params })
export const saveStandardCourse = (data: StandardCourseForm, id?: number) =>
  request.post<number>({ url, params: { id }, data })
export const changeStandardCourseStatus = (id: number, status: 0 | 1) =>
  request.put<boolean>({ url: url + '/state', params: { id, status } })
