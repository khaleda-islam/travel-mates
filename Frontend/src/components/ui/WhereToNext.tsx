// "Where to next?" headline: the word "next?" sits in an outlined, slightly tilted tag with a blue-to-violet tint.
export function WhereToNext({ className = '' }: { className?: string }) {
  return (
    <h1 className={`font-display font-bold tracking-tight ${className}`}>
      Where to{' '}
      <span className="inline-block -rotate-2 rounded-xl border-2 border-primary/70 bg-primary-soft px-2 italic">
        <span className="bg-linear-to-r from-primary to-accent bg-clip-text text-transparent">next?</span>
      </span>
    </h1>
  )
}
