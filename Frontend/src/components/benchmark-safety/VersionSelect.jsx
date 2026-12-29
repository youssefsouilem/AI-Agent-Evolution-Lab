import { AGENT_VERSIONS } from './mockData.js'

// Liste déroulante des versions d'agents, groupées par agent (autant d'agents que M1 en fournit).
// only = liste d'identifiants à proposer (sinon toutes les versions)
export default function VersionSelect({ value, onChange, width = 270, disabled, only }) {
  const list = only ? AGENT_VERSIONS.filter((a) => only.includes(a.id)) : AGENT_VERSIONS
  const agents = [...new Set(list.map((a) => a.agent))]
  return (
    <select value={value} disabled={disabled} style={{ width }} onChange={(e) => onChange(+e.target.value)}>
      {!agents.length && <option>Aucune version d’agent</option>}
      {agents.map((name) => (
        <optgroup key={name} label={name}>
          {list.filter((a) => a.agent === name).map((a) => (
            <option key={a.id} value={a.id}>{a.agent} {a.version}</option>
          ))}
        </optgroup>
      ))}
    </select>
  )
}
