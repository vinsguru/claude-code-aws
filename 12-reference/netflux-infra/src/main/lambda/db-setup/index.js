// Creates each service's PostgreSQL database and login user on the shared RDS instance.
// It connects with the master credentials, creates every user and database only when missing,
// sets each user's password from its own secret, and makes each user the owner of its database
// so the app can create its tables. Tables and seed data are left to the app.
// It runs on Create and Update, and does nothing on Delete.

const { SecretsManagerClient, GetSecretValueCommand } = require('@aws-sdk/client-secrets-manager');
const { Client } = require('pg');

const secrets = new SecretsManagerClient({});

exports.handler = async (event) => {
  const physicalResourceId = event.PhysicalResourceId ?? `${event.StackId}/database-setup`;
  if (event.RequestType === 'Delete') {
    return { PhysicalResourceId: physicalResourceId };
  }

  const { MasterSecretArn, Host, Port, MaintenanceDatabase, Databases } = event.ResourceProperties;
  const master = await readSecret(MasterSecretArn);
  const client = new Client({
    host: Host,
    port: Number(Port),
    user: master.username,
    password: master.password,
    database: MaintenanceDatabase,
    ssl: { rejectUnauthorized: true },
  });

  await client.connect();
  try {
    for (const database of Databases) {
      const credentials = await readSecret(database.SecretArn);
      await ensureUser(client, credentials.username, credentials.password);
      await ensureDatabase(client, database.DatabaseName, credentials.username);
    }
  } finally {
    await client.end();
  }

  return { PhysicalResourceId: physicalResourceId };
};

async function readSecret(secretArn) {
  const { SecretString } = await secrets.send(new GetSecretValueCommand({ SecretId: secretArn }));
  return JSON.parse(SecretString);
}

async function ensureUser(client, username, password) {
  const user = client.escapeIdentifier(username);
  const secret = client.escapeLiteral(password);
  const { rowCount } = await client.query('SELECT 1 FROM pg_roles WHERE rolname = $1', [username]);
  if (rowCount === 0) {
    await client.query(`CREATE ROLE ${user} WITH LOGIN PASSWORD ${secret}`);
  } else {
    await client.query(`ALTER ROLE ${user} WITH LOGIN PASSWORD ${secret}`);
  }
  // The master user must be a member of the role to create a database owned by it.
  await client.query(`GRANT ${user} TO CURRENT_USER`);
}

async function ensureDatabase(client, databaseName, owner) {
  const database = client.escapeIdentifier(databaseName);
  const user = client.escapeIdentifier(owner);
  const { rowCount } = await client.query('SELECT 1 FROM pg_database WHERE datname = $1', [databaseName]);
  if (rowCount === 0) {
    await client.query(`CREATE DATABASE ${database} OWNER ${user}`);
  } else {
    await client.query(`ALTER DATABASE ${database} OWNER TO ${user}`);
  }
}
