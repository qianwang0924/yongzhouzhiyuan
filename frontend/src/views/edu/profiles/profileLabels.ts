import type { Profile, ProfileKind } from '@/api/edu/profiles'

export const profileStatusLabel = (kind: ProfileKind, status: number) => {
  if (status === 0) return kind === 'TEACHER' ? '有效' : '在读'
  return status === 1 ? '停用' : '已毕业归档'
}

export const accountLabel = (row: Profile) =>
  row.username ? `${row.nickname || row.username}（${row.username}）` : `账号编号 ${row.userId}`
