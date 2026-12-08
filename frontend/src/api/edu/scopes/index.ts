import request from '@/config/axios'

export interface GrantRequest {
  roleId: number
  permission: string
  academicYearId?: number
  collegeId?: number
  expiresOn?: string
}

export interface GrantRecord extends Omit<GrantRequest, 'expiresOn'> {
  id: number
  expiresAt?: number | string
  revokedAt?: number | string
  createTime: number | string
  creator: string
  updater: string
}

export type GrantDomain = 'calendar' | 'org'
const root = (domain: GrantDomain) => domain === 'calendar' ? '/edu/scopes' : '/edu/scopes/org'

export const getGrantPage = (params: PageParam & { roleId?: number; permission?: string }, domain: GrantDomain = 'calendar') =>
  request.get<{ list: GrantRecord[]; total: number }>({ url: root(domain) + '/page', params })

export const grantScope = (data: GrantRequest, domain: GrantDomain = 'calendar') =>
  request.post({ url: root(domain) + '/grant', data })

export const revokeScope = (id: number, domain: GrantDomain = 'calendar') =>
  request.put({ url: root(domain) + '/revoke', params: { id } })

export const getScopeCollegeOptions = (keyword?: string) =>
  request.get<{ id: number; name: string }[]>({ url: '/edu/scopes/org/college-options', params: { keyword } })
