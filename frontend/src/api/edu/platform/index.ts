import request from '@/config/axios'
import type { OperationsTotals } from '@/api/edu/operations'

export interface PlatformBrand {
  name: string
  school: string
  logo: string
  schoolImage?: string
  color: string
  showTenants: boolean
}

export interface ManagementOverview {
  calendar?: { name: string; startsAt: string; endsAt: string } | null
  organizations?: Record<'COLLEGE' | 'OFFICE' | 'MAJOR' | 'GRADE' | 'ADMIN_CLASS', number>
  profiles?: { TEACHER: number; STUDENT: number }
  courses?: { total: number }
  offerings?: { total: number; recent: { id: number; courseId: number; name: string; status: number }[] }
  classCount?: number
  operations?: { semesterId?: number; semesterName?: string; totals: OperationsTotals } | null
}

export const getPlatformBrand = () =>
  request.get<PlatformBrand>({
    url: '/edu/brand/public',
    headers: { isToken: false },
    timeout: 2500,
    silent: true
  })

export const getSchoolTenantId = () => request.get<number>({
  url: '/edu/brand/school-login', headers: { isToken: false }, silent: true
})

export const getManagementOverview = () =>
  request.get<ManagementOverview>({ url: '/edu/management/overview', silent: true })

export const savePlatformBrand = (data: PlatformBrand) =>
  request.put<boolean>({ url: '/edu/brand', data })

export const verifyWorkspaceAccess = (kind: 'teaching' | 'learning') =>
  request.get<boolean>({ url: `/edu/workspaces/${kind}`, silent: true })
