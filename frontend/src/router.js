import { createRouter, createWebHistory } from 'vue-router'
import Home from './views/Home.vue'
import Login from './views/Login.vue'
import Register from './views/Register.vue'
import Personal from './views/Personal.vue'
import Admin from './views/Admin.vue'
import MovieDetail from './views/MovieDetail.vue'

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
    path: '/personal',
    name: 'Personal',
    component: Personal
  },
  {
    path: '/admin',
    name: 'Admin',
    component: Admin
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
