type Env = {
  ASSETS: { fetch(request: Request): Promise<Response> };
  BACKEND_URL?: string;
};

const HOP_BY_HOP = new Set([
  "connection",
  "keep-alive",
  "proxy-authenticate",
  "proxy-authorization",
  "te",
  "trailer",
  "transfer-encoding",
  "upgrade",
  "host",
]);

const PROXY_PREFIX = "/api/proxy";

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (!url.pathname.startsWith(PROXY_PREFIX)) {
      return env.ASSETS.fetch(request);
    }

    const backend = env.BACKEND_URL?.replace(/\/$/, "");
    if (!backend) {
      return new Response("BACKEND_URL is not configured for this Worker", { status: 500 });
    }

    const path = url.pathname.slice(PROXY_PREFIX.length);
    const target = `${backend}${path}${url.search}`;

    const headers = new Headers(request.headers);
    for (const name of HOP_BY_HOP) headers.delete(name);

    const hasBody = request.method !== "GET" && request.method !== "HEAD";

    const upstream = await fetch(target, {
      method: request.method,
      headers,
      body: hasBody ? await request.arrayBuffer() : undefined,
      redirect: "manual",
    });

    const responseHeaders = new Headers(upstream.headers);
    for (const name of HOP_BY_HOP) responseHeaders.delete(name);

    return new Response(upstream.body, {
      status: upstream.status,
      statusText: upstream.statusText,
      headers: responseHeaders,
    });
  },
};
