import { createRouter, createWebHistory } from 'vue-router'
import Home from './views/Home.vue'
import Login from './views/Login.vue'
import Register from './views/Register.vue'
import Personal from './views/Personal.vue'
import Admin from './views/Admin.vue'
import MovieDetail from './views/MovieDetail.vue'
import Onboarding from './views/Onboarding.vue'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: Home
  },
  {
    path: '/movie/:id',
    name: 'MovieDetail',
    component: MovieDetail
  },
  {
    path: '/login',
    name: 'Login',
    component: Login,
    meta: { hideNav: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: Register,
    meta: { hideNav: true }
  },
  {
    path: '/onboarding',
    name: 'Onboarding',
    component: Onboarding,
    meta: { hideNav: true, requiresAuth: true }
  },
    {
        path: '/category/:genre',
        name: 'Category',
        component: () => import('./views/Category.vue')
    },
    {
        path: '/director/:name',
        name: 'Director',
        component: () => import('./views/Category.vue') // 直接复用分类页面！
    },
    {
        path: '/actor/:name',
        name: 'Actor',
        component: () => import('./views/Category.vue') // 同样复用
    },
  {
    path: '/personal',
    name: 'Personal',
      component:Personal,
      meta: { requiresAuth: true }
  },
  {
    path: '/admin',
    name: 'Admin',
    component: Admin,
      meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})
router.beforeEach((to, from, next) => {
    const token = localStorage.getItem('token')
    if (to.meta.requiresAuth && !token) {
        next('/login')
    } else {
        next()
    }
})

export default router
