import { createBrowserRouter, Outlet } from 'react-router-dom'
import SessionProvider from '../context/SessionProvider'
import Protected from './Protected'
import AuthPage from '../pages/AuthPage'
import Dashboard from '../pages/Dashboard'
import { Accounts, AccountDetails, CreateAccount } from '../pages/Accounts'
import { History, Receipt } from '../pages/History'
import Transfer from '../pages/Transfer'
import NotFound from '../pages/NotFound'

export const router = createBrowserRouter([
  {
    element: (
      <SessionProvider>
        <Outlet />
      </SessionProvider>
    ),
    children: [
      { path: '/register', element: <AuthPage key="register" register /> },
      { path: '/login', element: <AuthPage key="login" /> },
      {
        element: <Protected />,
        children: [
          { index: true, element: <Dashboard /> },
          { path: 'accounts', element: <Accounts /> },
          { path: 'accounts/new', element: <CreateAccount /> },
          { path: 'accounts/:id', element: <AccountDetails /> },
          { path: 'transfer', element: <Transfer /> },
          { path: 'history', element: <History /> },
          { path: 'history/:reference', element: <Receipt /> },
          { path: '*', element: <NotFound /> },
        ],
      },
    ],
  },
])
