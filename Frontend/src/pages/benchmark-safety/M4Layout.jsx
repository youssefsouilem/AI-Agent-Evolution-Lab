import { Outlet } from 'react-router-dom'
import M1StatusBar from '../../components/benchmark-safety/M1StatusBar'
import AdminBanner from '../../components/benchmark-safety/AdminBanner'

// Cadre commun des écrans de M4 : état de M1 en haut + bandeau admin
export default function M4Layout() {
  return (
    <>
      <M1StatusBar />
      <AdminBanner />
      <Outlet />
    </>
  )
}
