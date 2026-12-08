import { defineStore } from 'pinia'
import { getPlatformBrand } from '@/api/edu/platform'
import { useAppStore } from '@/store/modules/app'

export const usePlatformBrandStore = defineStore('platformBrand', {
  state: () => ({
    name: import.meta.env.VITE_APP_TITLE,
    school: '',
    logo: '/edu-mark.svg',
    schoolImage: '/edu-school-lockup.png',
    color: '#2457B7',
    showTenants: false
  }),
  actions: {
    async refresh() {
      const brand = await getPlatformBrand()
      this.name = brand.name || import.meta.env.VITE_APP_TITLE
      this.school = brand.school
      this.logo = brand.logo || '/edu-mark.svg'
      this.schoolImage = brand.schoolImage || ''
      this.color = brand.color || '#2457B7'
      this.showTenants = brand.showTenants
      const app = useAppStore()
      app.setTitle(this.name)
      app.setTheme({ elColorPrimary: this.color })
      document.documentElement.style.setProperty('--edu-primary', this.color)
      document.querySelector<HTMLLinkElement>('link[rel="icon"]')?.setAttribute('href', this.logo)
    }
  }
})
