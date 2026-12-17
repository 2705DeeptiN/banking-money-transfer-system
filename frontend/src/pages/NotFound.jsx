import { Link } from 'react-router-dom'
export default function NotFound() {
  return (
    <div className="panel empty">
      <span className="link">404</span>
      <h1>Page not found</h1>
      <p>This link may be out of date.</p>
      <Link to="/" className="btn">
        Return to dashboard
      </Link>
    </div>
  )
}
