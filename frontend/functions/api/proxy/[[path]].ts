type ProxyContext = {
  request: Request;
  env: { BACKEND_URL?: string };
  params: { path?: string[] };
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

export const onRequest = async ({ request, env, params }: ProxyContext): Promise<Response> => {
  const backend = env.BACKEND_URL?.replace(/\/$/, "");
  if (!backend) {
    return new Response("BACKEND_URL is not configured for this Pages project", { status: 500 });
  }

  const segments = (params.path ?? []).map(encodeURIComponent).join("/");
  const target = `${backend}/${segments}${new URL(request.url).search}`;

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
};
