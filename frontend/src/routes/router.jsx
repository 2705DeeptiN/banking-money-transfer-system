import { createBrowserRouter, Outlet } from 'react-router-dom'
import SessionProvider from '../context/SessionProvider'
import Protected from './Protected'
import AuthPage from '../pages/AuthPage'

export const router = createBrowserRouter([{
  element: <SessionProvider><Outlet/></SessionProvider>,
  children: [
    { path: '/register', element: <AuthPage register/> },
    { path: '/login', element: <AuthPage/> },
    { path: '*', element: <Protected/> },
  ],
}])
