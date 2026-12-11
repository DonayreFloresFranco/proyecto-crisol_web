import { Navigate, Route, Routes } from 'react-router-dom'
import HealthPage from './features/health/HealthPage.jsx'
import AccessDeniedPage from './features/auth/AccessDeniedPage.jsx'
import LoginPage from './features/auth/LoginPage.jsx'
import { PublicOnly, RequireAuth, RequireRole } from './features/auth/RouteGuards.jsx'
import AppShell from './features/shell/AppShell.jsx'
import ClientManagementPage from './features/admin/ClientManagementPage.jsx'
import CatalogPage from './features/catalog/CatalogPage.jsx'
import ClientRequestPage from './features/requests/ClientRequestPage.jsx'
import ClientRequestTrackingPage from './features/requests/ClientRequestTrackingPage.jsx'
import AdvisorRequestsPage from './features/requests/AdvisorRequestsPage.jsx'
import AdvisorQuotesPage from './features/quotes/AdvisorQuotesPage.jsx'
import ClientQuotesPage from './features/quotes/ClientQuotesPage.jsx'
import ResponsibleOrdersPage from './features/orders/ResponsibleOrdersPage.jsx'
import ClientOrdersPage from './features/orders/ClientOrdersPage.jsx'
import HomePage from './features/home/HomePage.jsx'
import ReportsPage from './features/reports/ReportsPage.jsx'

function Panel({ roles, children }) {
  return (
    <RequireAuth>
      <AppShell>
        {roles ? <RequireRole roles={roles}>{children}</RequireRole> : children}
      </AppShell>
    </RequireAuth>
  )
}

export default function App() {
  return (
    <Routes>
      <Route path="/health" element={<HealthPage />} />
      <Route path="/login" element={<PublicOnly><LoginPage /></PublicOnly>} />
      <Route path="/access-denied" element={<Panel><AccessDeniedPage /></Panel>} />
      <Route path="/" element={<Panel><HomePage /></Panel>} />
      <Route path="/admin/clients" element={
        <Panel roles={['ADMINISTRADOR']}><ClientManagementPage /></Panel>
      } />
      <Route path="/catalog" element={
        <Panel roles={['ASESOR']}><CatalogPage /></Panel>
      } />
      <Route path="/requests/new" element={
        <Panel roles={['CLIENTE']}><ClientRequestPage /></Panel>
      } />
      <Route path="/requests/mine" element={
        <Panel roles={['CLIENTE']}><ClientRequestTrackingPage /></Panel>
      } />
      <Route path="/requests" element={
        <Panel roles={['ASESOR']}><AdvisorRequestsPage /></Panel>
      } />
      <Route path="/quotes" element={
        <Panel roles={['ASESOR']}><AdvisorQuotesPage /></Panel>
      } />
      <Route path="/quotes/mine" element={
        <Panel roles={['CLIENTE']}><ClientQuotesPage /></Panel>
      } />
      <Route path="/orders" element={
        <Panel roles={['RESPONSABLE_PEDIDOS']}><ResponsibleOrdersPage /></Panel>
      } />
      <Route path="/orders/mine" element={
        <Panel roles={['CLIENTE']}><ClientOrdersPage /></Panel>
      } />
      <Route path="/reports" element={
        <Panel roles={['ASESOR', 'RESPONSABLE_PEDIDOS']}><ReportsPage /></Panel>
      } />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
