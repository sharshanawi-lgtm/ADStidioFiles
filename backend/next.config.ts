import type { NextConfig } from 'next';

const baselineHeaders = [
  {key: 'X-Content-Type-Options', value: 'nosniff'},
  {key: 'Referrer-Policy', value: 'no-referrer'},
  {key: 'X-Frame-Options', value: 'DENY'},
  {key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()'}
];
const nextConfig: NextConfig = {
  poweredByHeader: false,
  async headers() {
    return [
      {source: '/(.*)', headers: baselineHeaders},
      {
        source: '/api/:path*',
        headers: [
          {key: 'Content-Security-Policy', value: "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"},
        ],
      },
    ];
  },
};
export default nextConfig;
