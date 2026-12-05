import { NextResponse } from 'next/server';

export async function GET() {
  return NextResponse.json(
    [
      {
        relation: ['delegate_permission/common.handle_all_urls'],
        target: {
          namespace: 'android_app',
          package_name: 'com.seekertap.solana',
          sha256_cert_fingerprints: [
            '3C:19:DE:E0:4B:8C:8F:F3:89:5A:E8:B2:81:0B:36:6D:AE:76:14:26:4F:3F:05:E6:6B:A2:96:70:0A:F4:61:11',
          ],
        },
      },
    ],
    {
      headers: {
        'Cache-Control': 'public, max-age=300',
        'Access-Control-Allow-Origin': '*',
      },
    },
  );
}
