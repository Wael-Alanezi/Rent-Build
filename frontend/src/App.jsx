import { Route, Routes } from 'react-router'
import AuthProvider from './context/AuthContext.jsx'
import Navbar from './components/Navbar.jsx'
import Footer from './components/Footer.jsx'
import ProtectedRoute from './components/ProtectedRoute.jsx'
import HomePage from './pages/public/HomePage.jsx'
import LoginPage from './pages/public/LoginPage.jsx'
import RegisterPage from './pages/public/RegisterPage.jsx'
import OwnerDashboard from './pages/owner/OwnerDashboard.jsx'
import VehicleFormPage from './pages/owner/VehicleFormPage.jsx'
import NotFoundPage from './pages/shared/NotFoundPage.jsx'

function owner(element) {
  return <ProtectedRoute roles={['OWNER']}>{element}</ProtectedRoute>
}

export default function App() {
  return (
    <AuthProvider>
      <div className="app">
        <Navbar />
        <main className="app-main">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/owner" element={owner(<OwnerDashboard />)} />
            <Route path="/owner/vehicles/new" element={owner(<VehicleFormPage />)} />
            <Route path="/owner/vehicles/:id/edit" element={owner(<VehicleFormPage />)} />
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </main>
        <Footer />
      </div>
    </AuthProvider>
  )
}
