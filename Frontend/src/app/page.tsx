import Link from "next/link";
import { buttonClass } from "@/components/ui/Button";
import { Icon, type IconName } from "@/components/ui/Icon";
import { kicker } from "@/components/ui/styles";
import { WhereToNext } from "@/components/ui/WhereToNext";
import { AuthShell } from "@/features/auth/AuthShell";

const features: { icon: IconName; title: string; body: string }[] = [
  { icon: "dollar", title: "Budget", body: "Log shared costs and see who owes what." },
  { icon: "calendar", title: "Calendar", body: "One day-by-day plan the whole group can see." },
  { icon: "image", title: "Photos", body: "Full-quality photos and videos in one gallery." },
];

export default function Home() {
  return (
    <AuthShell>
      <main className="flex flex-col gap-7">
        <p className={kicker}>Travel Mates / Home</p>
        <div className="-mt-3 space-y-3">
          <WhereToNext className="text-5xl leading-[1.1]" />
          <p className="text-lg leading-relaxed text-muted-foreground">
            Plan your group trip, split costs and share photos — all in one place.
          </p>
        </div>

        <ul className="flex flex-col gap-3">
          {features.map((feature) => (
            <li key={feature.title} className="flex items-start gap-3">
              <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-primary-soft text-primary">
                <Icon name={feature.icon} className="size-5" />
              </span>
              <span>
                <span className="block font-semibold">{feature.title}</span>
                <span className="text-sm text-muted-foreground">{feature.body}</span>
              </span>
            </li>
          ))}
        </ul>

        <div className="flex flex-col gap-3 sm:flex-row">
          <Link href="/login" className={buttonClass("primary", "min-h-12 flex-1 text-base")}>
            Log in
            <Icon name="arrowRight" />
          </Link>
          <Link href="/register" className={buttonClass("secondary", "min-h-12 flex-1 text-base")}>
            Create an account
          </Link>
        </div>
      </main>
    </AuthShell>
  );
}
