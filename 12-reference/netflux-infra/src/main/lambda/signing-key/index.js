// Generates the RSA key pair that user-service signs JWTs with, on the first deploy only.
// It writes the private key and key ID to the signing key secret, and publishes the public key
// as /.well-known/jwks.json, with /.well-known/openid-configuration, to the JWKS bucket.
// Update and Delete events do nothing, so the key is never regenerated.
// A Create event reuses a key already stored in the secret instead of generating a new one.

const { createHash, generateKeyPairSync, createPrivateKey, createPublicKey } = require('node:crypto');
const { SecretsManagerClient, GetSecretValueCommand, PutSecretValueCommand } = require('@aws-sdk/client-secrets-manager');
const { S3Client, PutObjectCommand } = require('@aws-sdk/client-s3');

const secrets = new SecretsManagerClient({});
const s3 = new S3Client({});

const JWKS_KEY = '.well-known/jwks.json';
const DISCOVERY_KEY = '.well-known/openid-configuration';
const ALGORITHM = 'RS256';
const MODULUS_LENGTH = 2048;

exports.handler = async (event) => {
  const physicalResourceId = event.PhysicalResourceId ?? `${event.StackId}/signing-key`;
  if (event.RequestType !== 'Create') {
    return { PhysicalResourceId: physicalResourceId };
  }

  const { SecretArn, BucketName, Issuer } = event.ResourceProperties;
  const signingKey = (await readStoredKey(SecretArn)) ?? (await storeNewKey(SecretArn));

  const jwk = createPublicKey(createPrivateKey(signingKey.private_key)).export({ format: 'jwk' });
  const jwks = { keys: [{ kty: jwk.kty, n: jwk.n, e: jwk.e, kid: signingKey.kid, use: 'sig', alg: ALGORITHM }] };
  const discovery = {
    issuer: Issuer,
    jwks_uri: `${Issuer}/${JWKS_KEY}`,
    id_token_signing_alg_values_supported: [ALGORITHM],
  };

  await putJson(BucketName, JWKS_KEY, jwks);
  await putJson(BucketName, DISCOVERY_KEY, discovery);

  return { PhysicalResourceId: physicalResourceId, Data: { KeyId: signingKey.kid } };
};

async function readStoredKey(secretArn) {
  const { SecretString } = await secrets.send(new GetSecretValueCommand({ SecretId: secretArn }));
  try {
    const stored = JSON.parse(SecretString);
    return stored.private_key && stored.kid ? stored : null;
  } catch {
    return null;
  }
}

async function storeNewKey(secretArn) {
  const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: MODULUS_LENGTH });
  const signingKey = {
    private_key: privateKey.export({ type: 'pkcs8', format: 'pem' }),
    kid: thumbprint(publicKey.export({ format: 'jwk' })),
  };
  await secrets.send(new PutSecretValueCommand({ SecretId: secretArn, SecretString: JSON.stringify(signingKey) }));
  return signingKey;
}

// RFC 7638 JWK thumbprint, used as the key ID.
function thumbprint(jwk) {
  const canonical = JSON.stringify({ e: jwk.e, kty: jwk.kty, n: jwk.n });
  return createHash('sha256').update(canonical).digest('base64url');
}

async function putJson(bucket, key, body) {
  await s3.send(new PutObjectCommand({
    Bucket: bucket,
    Key: key,
    Body: JSON.stringify(body),
    ContentType: 'application/json',
  }));
}
