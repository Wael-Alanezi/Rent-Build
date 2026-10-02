import { Route, Routes } from 'react-router'
import AuthProvider from './context/AuthContext.jsx'
import CompareProvider from './context/CompareContext.jsx'
import Navbar from './components/Navbar.jsx'
import Footer from './components/Footer.jsx'
import ProtectedRoute from './components/ProtectedRoute.jsx'
import CompareTray from './components/CompareTray.jsx'
import HomePage from './pages/public/HomePage.jsx'
import LoginPage from './pages/public/LoginPage.jsx'
import RegisterPage from './pages/public/RegisterPage.jsx'
import SearchPage from './pages/public/SearchPage.jsx'
import VehicleDetailsPage from './pages/public/VehicleDetailsPage.jsx'
import ComparePage from './pages/public/ComparePage.jsx'
import OwnerDashboard from './pages/owner/OwnerDashboard.jsx'
import VehicleFormPage from './pages/owner/VehicleFormPage.jsx'
import BookingRequestsPage from './pages/owner/BookingRequestsPage.jsx'
import MyBookingsPage from './pages/renter/MyBookingsPage.jsx'
import PaymentPage from './pages/renter/PaymentPage.jsx'
import PaymentCallbackPage from './pages/renter/PaymentCallbackPage.jsx'
import NotFoundPage from './pages/shared/NotFoundPage.jsx'
import MessagesPage from './pages/shared/MessagesPage.jsx'
import AdminPage from './pages/admin/AdminPage.jsx'

function owner(element) {
  return <ProtectedRoute roles={['OWNER']}>{element}</ProtectedRoute>
}

function members(element) {
  return <ProtectedRoute roles={['OWNER', 'RENTER']}>{element}</ProtectedRoute>
}

function admin(element) {
  return <ProtectedRoute roles={['ADMIN']}>{element}</ProtectedRoute>
}

function renter(element) {
  return <ProtectedRoute roles={['RENTER']}>{element}</ProtectedRoute>
}

export default function App() {
  return (
    <AuthProvider>
      <CompareProvider>
      <div className="app">
        <Navbar />
        <main className="app-main">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/vehicles" element={<SearchPage />} />
            <Route path="/vehicles/:id" element={<VehicleDetailsPage />} />
            <Route path="/compare" element={<ComparePage />} />
            <Route path="/bookings" element={renter(<MyBookingsPage />)} />
            <Route path="/payments/callback" element={renter(<PaymentCallbackPage />)} />
            <Route path="/payments/:bookingId" element={renter(<PaymentPage />)} />
            <Route path="/owner" element={owner(<OwnerDashboard />)} />
            <Route path="/owner/bookings" element={owner(<BookingRequestsPage />)} />
            <Route path="/owner/vehicles/new" element={owner(<VehicleFormPage />)} />
            <Route path="/owner/vehicles/:id/edit" element={owner(<VehicleFormPage />)} />
            <Route path="/messages" element={members(<MessagesPage />)} />
            <Route path="/messages/:conversationId" element={members(<MessagesPage />)} />
            <Route path="/admin" element={admin(<AdminPage />)} />
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </main>
        <CompareTray />
        <Footer />
      </div>
      </CompareProvider>
    </AuthProvider>
  )
}
