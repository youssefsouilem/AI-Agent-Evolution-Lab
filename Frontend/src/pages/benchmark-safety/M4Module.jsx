import { ToastProvider } from '../../components/common/ToastContext'
import { RoleProvider } from '../../components/common/RoleContext'
import { M4Provider } from '../../components/benchmark-safety/M4Provider'
import M4Layout from './M4Layout'
import '../../components/benchmark-safety/m4.css'

// Cadre du module M4 : messages, rôle, données (démo ou vrai backend) et style limité à .m4app
export default function M4Module() {
  return (
    <div className="m4app">
      <ToastProvider>
        <RoleProvider>
          <M4Provider>
            <M4Layout />
          </M4Provider>
        </RoleProvider>
      </ToastProvider>
    </div>
  )
}
