// 临时脚本：用已知 JWT secret 签发测试 access token，仅用于本地联调
const crypto = require('crypto');
const userId = Number(process.argv[2] || 14);
const username = process.argv[3] || 'admin';
const secret = 'orange-resume-mvp-jwt-secret-2026';
const b64url = (s) => Buffer.from(s).toString('base64url');
const header = b64url(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
const now = Math.floor(Date.now() / 1000);
const payload = b64url(JSON.stringify({
  sub: String(userId), userId, username,
  jti: 'smoke-' + now, type: 'access',
  iat: now, exp: now + 7200,
}));
const sig = crypto.createHmac('sha256', secret).update(header + '.' + payload).digest('base64url');
process.stdout.write(header + '.' + payload + '.' + sig);
