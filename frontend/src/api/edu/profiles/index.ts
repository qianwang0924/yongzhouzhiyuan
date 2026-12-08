import request from '@/config/axios'
import type { NamedOption } from '@/api/edu/organization'

export type ProfileKind = 'TEACHER' | 'STUDENT'
export type ProfileAction = 'add' | 'query' | 'edit' | 'transfer' | 'state'
export type PlacementAction = 'add' | 'transfer'
export type ProfileState = 'ENABLE' | 'DISABLE' | 'ARCHIVE'

export interface ProfileFields {
  code?: string
  title?: string
}

export interface Placement {
  collegeId?: number
  unitId?: number
}

export interface Profile extends ProfileFields, Placement {
  code: string
  id: number
  userId: number
  username?: string
  nickname?: string
  collegeId: number
  collegeName: string
  unitName?: string
  status: number
}

export interface ProfileHistory {
  id: number
  event: 'CREATE' | 'TRANSFER' | ProfileState
  orgBefore?: string
  orgAfter: string
  fromStatus?: number
  toStatus: number
  effectiveAt: string | number
  reason?: string
  creator?: string
}

export interface ProfileFilter extends PageParam {
  userId?: number
  code?: string
  collegeId?: number
  status?: number
}

type Page<T> = { list: T[]; total: number }
type Scope = { tenantWide: boolean; collegeIds: number[] }
export type ProfileCapabilities = Partial<Record<`edu:profile:${ProfileAction}`, Scope>>

const root = '/edu/profiles'
export const getProfiles = (kind: ProfileKind, params: ProfileFilter) =>
  request.get<Page<Profile>>({ url: `${root}/${kind}/page`, params })
export const getProfile = (kind: ProfileKind, id: number) =>
  request.get<Profile>({ url: `${root}/${kind}/get`, params: { id } })
export const getProfileHistory = (kind: ProfileKind, id: number, page: PageParam) =>
  request.get<Page<ProfileHistory>>({ url: `${root}/${kind}/history`, params: { id, ...page } })
export const getProfileCapabilities = () =>
  request.get<ProfileCapabilities>({ url: `${root}/capabilities` })
export const getProfileColleges = (action: 'list' | PlacementAction, keyword = '') =>
  request.get<NamedOption[]>({
    url: `${root}/college-options`,
    params: { permission: `edu:profile:${action}`, keyword }
  })
export const getProfileUnits = (kind: ProfileKind, action: PlacementAction, collegeId: number, keyword = '') =>
  request.get<NamedOption[]>({
    url: `${root}/${kind}/unit-options`,
    params: { collegeId, permission: `edu:profile:${action}`, keyword }
  })
export const getProfileAccounts = (collegeId: number, username: string) =>
  request.get<NamedOption[]>({ url: `${root}/account-options`, params: { collegeId, username } })
export const createProfile = (kind: ProfileKind, data: ProfileFields & Placement & { userId?: number }) =>
  request.post<number>({ url: `${root}/${kind}/create`, data })
export const updateProfile = (kind: ProfileKind, id: number, data: ProfileFields) =>
  request.put({ url: `${root}/${kind}/update`, params: { id }, data })
export const transferProfile = (kind: ProfileKind, id: number, data: Placement & { reason: string }) =>
  request.put({ url: `${root}/${kind}/transfer`, params: { id }, data })
export const changeProfileState = (kind: ProfileKind, id: number, action: ProfileState, reason: string) =>
  request.put({ url: `${root}/${kind}/state`, params: { id }, data: { action, reason } })
