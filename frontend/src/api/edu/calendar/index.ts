import request from '@/config/axios'

export interface CalendarRecord {
  id: number
  academicYearId?: number
  code: string
  name: string
  startsAt: string
  endsAt: string
  status: number
  currentFlag?: boolean
}

export type CalendarForm = Pick<CalendarRecord, 'name' | 'startsAt' | 'endsAt'> & {
  academicYearId?: number
}

export interface CalendarQuery extends PageParam {
  keyword?: string
  status?: number
  academicYearId?: number
}

export type CalendarKind = 'years' | 'semesters'
export type CalendarAction = 'add' | 'edit' | 'activate' | 'archive'
export type CalendarCapabilities = Partial<Record<`edu:calendar:${CalendarAction}`, {
  tenantWide: boolean
  yearIds: number[]
}>>

const root = '/edu/calendar'
export const getCalendarPage = (kind: CalendarKind, params: CalendarQuery) =>
  request.get<{ list: CalendarRecord[]; total: number }>({ url: `${root}/${kind}/page`, params })

export const getCalendarCapabilities = () =>
  request.get<CalendarCapabilities>({ url: `${root}/capabilities` })

export const saveCalendar = (kind: CalendarKind, data: CalendarForm, id?: number) =>
  id === undefined
    ? request.post({ url: `${root}/${kind}/create`, data })
    : request.put({ url: `${root}/${kind}/update`, params: { id }, data })

export const archiveCalendar = (kind: CalendarKind, id: number) =>
  request.put({ url: `${root}/${kind}/archive`, params: { id } })

export const setSemesterEnabled = (id: number, enabled: boolean) =>
  request.put({ url: `${root}/semesters/enabled`, params: { id, enabled } })

export const setCurrentSemester = (id: number) =>
  request.put({ url: `${root}/semesters/current`, params: { id } })
