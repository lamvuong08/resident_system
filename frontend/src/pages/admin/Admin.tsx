import { Outlet } from 'react-router-dom'
import Sidebar from '../../components/Sidebar'
import AdminChatWidget from '../../components/chat/AdminChatWidget'
import '../../styles/sidebar.css'

const AdminPage = () => {
  return (
    <div className="admin-root">
      <Sidebar />
      <main className="admin-main">
        <Outlet />
      </main>
      <AdminChatWidget />
    </div>
  )
}

export default AdminPage
