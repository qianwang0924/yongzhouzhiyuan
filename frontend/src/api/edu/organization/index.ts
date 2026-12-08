import request from '@/config/axios'

export type OrganizationKind = 'COLLEGE' | 'OFFICE' | 'MAJOR' | 'GRADE' | 'ADMIN_CLASS'
export type OrganizationAction = 'query' | 'add' | 'edit' | 'disable'
export interface OrganizationForm {
  name: string
  code?: string
  deptId?: number
  collegeId?: number
  majorId?: number
  gradeLevelId?: number
  entryYear?: number
}
export interface OrganizationRecord extends OrganizationForm {
  id: number
  status: number
  deptName?: string
  collegeName?: string
  majorName?: string
  gradeName?: string
}
export interface OrganizationQuery extends PageParam {
  keyword?: string
  status?: number
  collegeId?: number
}
export type OrgCapabilities = Partial<Record<`edu:org:${OrganizationAction}`, {
  tenantWide: boolean
  collegeIds: number[]
}>>
export interface NamedOption { id: number; name: string }

const root = '/edu/org'
export const getOrganizationPage = (kind: OrganizationKind, params: OrganizationQuery) =>
  request.get<{ list: OrganizationRecord[]; total: number }>({ url: `${root}/${kind}/page`, params })
export const getOrganization = (kind: OrganizationKind, id: number) =>
  request.get<OrganizationRecord>({ url: `${root}/${kind}/get`, params: { id } })
export const getOrganizationCapabilities = () =>
  request.get<OrgCapabilities>({ url: `${root}/capabilities` })
export const getOrganizationStatistics = () =>
  request.get<Record<OrganizationKind, number>>({ url: `${root}/statistics` })
export const getDepartmentOptions = (collegeId?: number) =>
  request.get<NamedOption[]>({ url: `${root}/department-options`, params: { collegeId } })
export const saveOrganization = (kind: OrganizationKind, data: OrganizationForm, id?: number) =>
  id === undefined
    ? request.post({ url: `${root}/${kind}/create`, data })
    : request.put({ url: `${root}/${kind}/update`, params: { id }, data })
export const setOrganizationEnabled = (kind: OrganizationKind, id: number, enabled: boolean) =>
  request.put({ url: `${root}/${kind}/enabled`, params: { id, enabled } })
