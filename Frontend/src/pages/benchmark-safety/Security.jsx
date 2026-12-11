import PageHead from '../../components/common/PageHead'
import SecurityTab from '../../components/benchmark-safety/SecurityTab'

// Page « Sécurité » : indépendante des benchmarks (les tests portent sur une version d'agent)
export default function Security() {
  return (
    <>
      <PageHead title="Sécurité" subtitle="Testez la version d’un agent avec 6 pièges. M4 envoie le piège à M1 et compare les appels d’outils observés." />
      <SecurityTab />
    </>
  )
}
