import request from '@/config/axios'
import type { NamedOption, OrganizationKind } from '@/api/edu/organization'
import type { Placement, ProfileKind } from '@/api/edu/profiles'

export type BatchAction = 'validate' | 'commit' | 'export' | 'account'
export type ExportSource = ProfileKind | OrganizationKind
export type BatchStatus = 'READY' | 'INVALID' | 'APPLIED' | 'EXPIRED'
export interface Batch {
  id: number
  kind: ProfileKind
  collegeId: number
  unitId?: number
  createAccounts: boolean
  rowCount: number
  createdAccounts: number
  status: BatchStatus
  createTime?: string | number
  expiresAt: string | number
  issues: { line: number; error: string }[]
}

interface BatchScope {
  tenantWide: boolean
  collegeIds: number[]
}
export type BatchCapabilities = Partial<Record<`edu:batch:${BatchAction}`, BatchScope>>
export interface BatchFilter {
  collegeId?: number
  status?: number
  keyword?: string
}

const root = '/edu/batches'
export const getBatches = (params: PageParam) =>
  request.get<{ list: Batch[]; total: number }>({ url: `${root}/page`, params })
export const getBatch = (id: number) =>
  request.get<Batch>({ url: `${root}/get`, params: { id } })
export const getBatchCapabilities = () =>
  request.get<BatchCapabilities>({ url: `${root}/capabilities` })
export const getBatchColleges = (permission: 'validate' | 'export', keyword: string) =>
  request.get<NamedOption[]>({ url: '/edu/profiles/college-options', params: {
    permission: `edu:batch:${permission}`, keyword
  } })
export const getBatchUnits = (kind: ProfileKind, collegeId: number, keyword: string) =>
  request.get<NamedOption[]>({ url: `/edu/profiles/${kind}/unit-options`, params: {
    permission: 'edu:batch:validate', collegeId, keyword
  } })
export const downloadBatchTemplate = (kind: ProfileKind) =>
  request.download({ url: `${root}/${kind}/template` })
export const previewBatch = async (kind: ProfileKind, target: Placement & { createAccounts: boolean }, file: File) => {
  const data = new FormData()
  data.append('file', file)
  const response = await request.upload<{ data: Batch }>({ url: `${root}/${kind}/validate`, params: target, data })
  return response.data
}
export const commitBatch = (id: number) =>
  request.post<Batch>({ url: `${root}/commit`, params: { id } })
export const exportBatchData = (source: ExportSource, { keyword, ...filter }: BatchFilter) => {
  const profiles = source === 'TEACHER' || source === 'STUDENT'
  return request.download({
    url: `${root}/${profiles ? 'profiles' : 'organizations'}/${source}/export`,
    params: { ...filter, [profiles ? 'code' : 'keyword']: keyword }
  })
}
