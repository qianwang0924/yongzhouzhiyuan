<template>
  <ContentWrap>
    <h1 class="text-24px mt-0">开课与教学班</h1>
    <el-select v-model="courseId" filterable remote :remote-method="findCourses" placeholder="选择课程" class="!w-280px">
      <el-option v-for="course in courses" :key="course.id" :label="`${course.name}（${course.code}）`" :value="course.id" />
    </el-select>
    <TeachingRunPanel v-if="courseId" :key="courseId" :course-id="courseId" class="mt-18px" />
    <el-empty v-else description="请选择已授权的课程" />
  </ContentWrap>
</template>

<script setup lang="ts">
import { getCourses, type Course } from '@/api/edu/courses'
import TeachingRunPanel from './TeachingRunPanel.vue'
defineOptions({ name: 'EduRuns' })
const router = useRoute()
const value = Number(router.query.courseId)
const courseId = ref<number | undefined>(Number.isSafeInteger(value) && value > 0 ? value : undefined)
const courses = ref<Course[]>([])
let request = 0
async function findCourses(keyword = '') {
  const id = ++request
  const page = await getCourses({ pageNo: 1, pageSize: 50, keyword })
  if (request === id) courses.value = page.list
}
onMounted(() => findCourses())
</script>
