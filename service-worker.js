const CACHE_NAME = "hamrah-yar-v4";
const CORE_FILES = ["./", "./index.html", "./manifest.json", "./quran/surahs.json", "./quran/translations.json", "./quran/reciters.json"];

self.addEventListener("install", event => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE_NAME);
    await cache.addAll(CORE_FILES);
    await self.skipWaiting();
  })());
});

self.addEventListener("activate", event => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter(key => key !== CACHE_NAME).map(key => caches.delete(key)));
    await self.clients.claim();
  })());
});

self.addEventListener("fetch", event => {
  const request = event.request;
  if (request.method !== "GET") return;
  const url = new URL(request.url);
  const isSameOrigin = url.origin === self.location.origin;
  event.respondWith((async () => {
    const cache = await caches.open(CACHE_NAME);
    const cached = await cache.match(request);
    if (cached) {
      if (isSameOrigin && (url.pathname.includes('/quran/') || url.pathname.includes('/assets/'))) {
        event.waitUntil(fetch(request).then(response => {
          if (response.ok) return cache.put(request, response.clone());
        }).catch(() => {}));
      }
      return cached;
    }
    try {
      const response = await fetch(request);
      if (response.ok && isSameOrigin && (request.mode === "navigate" || (url.pathname.includes('/quran/') || url.pathname.includes('/assets/')))) {
        await cache.put(request, response.clone());
      }
      return response;
    } catch (error) {
      if (request.mode === "navigate") return (await cache.match("./index.html")) || Response.error();
      throw error;
    }
  })());
});
