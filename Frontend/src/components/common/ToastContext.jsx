import { createContext, useCallback, useContext, useRef, useState } from 'react'

const ToastContext = createContext(() => {})
export const useToast = () => useContext(ToastContext)

// Petit message en bas de l'écran : const toast = useToast(); toast('Fait !')
export function ToastProvider({ children }) {
  const [msg, setMsg] = useState('')
  const timer = useRef()
  const toast = useCallback((m) => {
    setMsg(m)
    clearTimeout(timer.current)
    timer.current = setTimeout(() => setMsg(''), 2600)
  }, [])
  return (
    <ToastContext.Provider value={toast}>
      {children}
      <div id="toast" role="status" className={msg ? 'on' : ''}>{msg}</div>
    </ToastContext.Provider>
  )
}
