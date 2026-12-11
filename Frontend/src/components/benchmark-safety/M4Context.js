import { createContext, useContext } from 'react'
import { requiredExams } from './score.js'

// Contexte partagé par les deux fournisseurs : M4MockProvider (données de démonstration) et M4ApiProvider (vrai backend).
export const M4Context = createContext(null)
export const useM4 = () => useContext(M4Context)

// Règle de panne : 1 essai + 3 relances (attentes 1 s, 2 s, 4 s), puis ERROR. Jamais PASSED.
export const RETRY_DELAYS = [1000, 2000, 4000]
export const finalExamCount = (b) => b.challenges.filter((c) => c.split === 'VALIDATION').length
export { requiredExams }
