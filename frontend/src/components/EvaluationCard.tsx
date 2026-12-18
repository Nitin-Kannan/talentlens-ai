import { useState } from 'react'
import type { Evaluation } from '../api.ts'

type EvaluationCardProps = {
  evaluation: Evaluation
  rank: number
}

function scoreColour(score: number | null): string {
  if (score === null) return 'bg-slate-100 text-slate-500'
  if (score >= 70) return 'bg-emerald-100 text-emerald-700'
  if (score >= 45) return 'bg-amber-100 text-amber-700'
  return 'bg-red-100 text-red-700'
}

type StrengthGroup = {
  requirements: string[]
  evidence: string
}

function groupStrengths(strengths: string[]): StrengthGroup[] {
  const groups: StrengthGroup[] = []
  const byEvidence = new Map<string, StrengthGroup>()
  for (const item of strengths) {
    const separator = item.indexOf(': ')
    const requirement = separator === -1 ? item.trim() : item.slice(0, separator).trim()
    const evidence = separator === -1 ? '' : item.slice(separator + 2).trim()
    const existing = evidence ? byEvidence.get(evidence) : undefined
    if (existing) {
      existing.requirements.push(requirement)
    } else {
      const group = { requirements: [requirement], evidence }
      groups.push(group)
      if (evidence) byEvidence.set(evidence, group)
    }
  }
  return groups
}

function StrengthItem({ group }: { group: StrengthGroup }) {
  const [expanded, setExpanded] = useState(false)

  return (
    <li>
      <p className="font-medium text-slate-800">{group.requirements.join(' · ')}</p>
      {group.evidence && (
        <p
          onClick={() => setExpanded(!expanded)}
          title={expanded ? 'Show less' : 'Show more'}
          className={`mt-0.5 cursor-pointer text-xs text-slate-500 ${expanded ? '' : 'line-clamp-2'}`}
        >
          {group.evidence}
        </p>
      )}
    </li>
  )
}

export default function EvaluationCard({ evaluation, rank }: EvaluationCardProps) {
  const failed = evaluation.status === 'FAILED'

  return (
    <article className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-start justify-between gap-4">
        <div>
          <p className="text-xs font-medium uppercase tracking-wide text-slate-400">#{rank}</p>
          <h3 className="mt-1 font-semibold">{evaluation.originalFilename}</h3>
          <p className="mt-1 text-sm text-slate-500">
            Similarity {evaluation.similarityScore.toFixed(3)}
            {evaluation.llmScore !== null && <> · LLM score {evaluation.llmScore}</>}
          </p>
        </div>
        <div className={`rounded-lg px-3 py-2 text-center ${scoreColour(evaluation.finalScore)}`}>
          <p className="text-2xl font-bold">
            {evaluation.finalScore !== null ? evaluation.finalScore.toFixed(1) : '—'}
          </p>
          <p className="text-xs">final score</p>
        </div>
      </div>

      {failed ? (
        <p className="mt-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          Evaluation failed: {evaluation.reasoning}
        </p>
      ) : (
        <>
          <p className="mt-4 text-sm text-slate-700">{evaluation.reasoning}</p>
          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <h4 className="text-sm font-semibold text-emerald-700">Strengths</h4>
              <ul className="mt-2 list-disc space-y-2 pl-5 text-sm text-slate-700">
                {groupStrengths(evaluation.strengths).map((group, index) => (
                  <StrengthItem key={`strengths-${index}`} group={group} />
                ))}
              </ul>
            </div>
            <div>
              <h4 className="text-sm font-semibold text-amber-700">Gaps</h4>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
                {evaluation.gaps.map((item, index) => (
                  <li key={`gaps-${index}`}>{item}</li>
                ))}
              </ul>
            </div>
          </div>
        </>
      )}
    </article>
  )
}
