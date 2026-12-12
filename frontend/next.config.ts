import type { NextConfig } from "next";
import { PHASE_DEVELOPMENT_SERVER } from "next/constants";

const backend =
  process.env.BACKEND_URL?.replace(/\/$/, "") || "http://localhost:8080";

export default function config(phase: string): NextConfig {
  const nextConfig: NextConfig = {
    // Cloudflare Pages serves the static export produced in `out/`.
    output: "export",
    // The default image loader needs a Next.js server; serve the files as-is.
    images: { unoptimized: true },
  };

  // A static export drops custom routes, so only the dev server rewrites.
  // In production functions/api/proxy/[[path]].ts forwards /api/proxy/*.
  if (phase === PHASE_DEVELOPMENT_SERVER) {
    nextConfig.rewrites = async () => [
      {
        source: "/api/proxy/:path*",
        destination: `${backend}/:path*`,
      },
    ];
  }

  return nextConfig;
}
