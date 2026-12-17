export default function PlaceholderPage() {
  return (
    <main className="grid min-h-dvh place-items-center bg-slate-950 px-6 text-white">
      <section className="max-w-xl">
        <p className="flex items-center gap-3 text-sm font-medium text-emerald-300">
          <span aria-hidden="true" className="h-px w-8 bg-current" />
          Project preview
        </p>
        <h1 className="my-5 text-4xl font-semibold tracking-tight sm:text-6xl">
          Banking Money Transfer System
        </h1>
        <p className="leading-7 text-slate-300">
          This simulator is under development. No real money is involved.
        </p>
      </section>
    </main>
  )
}
