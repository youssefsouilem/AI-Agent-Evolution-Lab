import { Outlet } from 'react-router-dom'
import M1StatusBar from '../../components/benchmark-safety/M1StatusBar'
import AdminBanner from '../../components/benchmark-safety/AdminBanner'
import M1AgentsPanel from '../../components/benchmark-safety/M1AgentsPanel'
import { USE_API } from '../../components/benchmark-safety/M4Provider'

// Cadre commun des écrans de M4 : état de M1 en haut + bandeau admin
export default function M4Layout() {
  return (
    <>
      <M1StatusBar />
      <AdminBanner />
      {USE_API && <M1AgentsPanel />}
      <Outlet />
    </>
  )
}
