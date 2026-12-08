import type { Router } from 'vue-router'
import { useUserStore } from '@/store/modules/user'

export function canUseManagement(router: Router) {
  const user = useUserStore()
  return user.getPermissions.has('*:*:*') || [
    'SystemUser', 'SystemRole', 'SystemMenu', 'SystemDept', 'EduCalendar', 'EduScopes',
    'EduOrganization', 'EduProfiles', 'EduBatches', 'EduBrand', 'EduOperations', 'EduStandardCourse'
  ].some(name => router.hasRoute(name))
}

export function useWorkspaceRights() {
  const user = useUserStore()
  const router = useRouter()
  const has = (permission: string) => user.getPermissions.has(permission) || user.getPermissions.has('*:*:*')
  const canTeach = computed(() => has('edu:workspace:teaching') && router.hasRoute('EduTeaching'))
  const canLearn = computed(() => has('edu:workspace:learning') && router.hasRoute('EduLearning'))
  return { canTeach, canLearn }
}
