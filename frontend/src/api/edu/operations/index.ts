import request from '@/config/axios'

export interface OperationsTotals {
  courses: number
  offerings: number
  classes: number
  teachers: number
  enrollments: number
  students: number
}

interface OperationsGroup extends OperationsTotals {
  collegeId: number
  collegeName: string
  majorId?: number
  majorName?: string
  semesterId: number
  semesterName: string
}

export interface OperationsReport {
  totals: OperationsTotals
  groups: OperationsGroup[]
  teachers: { userId: number; name?: string; offerings: number; classes: number }[]
  sizes: { bucket: number; classes: number }[]
}

export interface OperationsFilter {
  collegeId?: number
  majorId?: number
  semesterId?: number
}

export const getOperations = (params: OperationsFilter) =>
  request.get<OperationsReport>({ url: '/edu/management/operations', params })
