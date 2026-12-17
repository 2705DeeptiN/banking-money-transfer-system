import { Navigate } from 'react-router-dom'
import { useSession } from '../context/session'
import PlaceholderPage from '../pages/PlaceholderPage'

export default function Protected() {
  const { user } = useSession()
  return user ? <PlaceholderPage/> : <Navigate to="/login" replace/>
}
