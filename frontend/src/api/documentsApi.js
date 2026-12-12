const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/+$/, '');

async function handleResponse(response) {
  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json') || contentType.includes('application/problem+json');
  const body = isJson ? await response.json() : await response.text();

  if (!response.ok) {
    // Soporta ProblemDetail (RFC 7807) retornado por GlobalExceptionHandler en Spring Boot
    const message =
      (typeof body === 'object' && body !== null && (body.detail || body.message || body.title)) ||
      (typeof body === 'string' && body) ||
      `Error HTTP ${response.status}`;
    throw new Error(message);
  }

  return body;
}

export async function requestUploadUrl(fileName, contentType) {
  const response = await fetch(`${API_BASE_URL}/api/documents/upload-url`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fileName, contentType }),
  });
  return handleResponse(response);
}

export async function uploadFileToS3(uploadUrl, file) {
  const response = await fetch(uploadUrl, {
    method: 'PUT',
    headers: {
      'Content-Type': file.type || 'application/octet-stream',
    },
    body: file,
  });

  if (!response.ok) {
    throw new Error(`Error subiendo archivo a S3 (HTTP ${response.status})`);
  }
}

export async function uploadDocument(file) {
  const contentType = file.type || inferContentType(file.name);
  const { documentId, uploadUrl, s3Key } = await requestUploadUrl(file.name, contentType);
  await uploadFileToS3(uploadUrl, file);
  return { documentId, s3Key };
}

export async function listDocuments(status = '') {
  const params = status ? `?status=${encodeURIComponent(status)}` : '';
  const response = await fetch(`${API_BASE_URL}/api/documents${params}`);
  return handleResponse(response);
}

export async function getDocument(documentId) {
  const response = await fetch(`${API_BASE_URL}/api/documents/${encodeURIComponent(documentId)}`);
  return handleResponse(response);
}

export async function approveDocument(documentId) {
  const response = await fetch(`${API_BASE_URL}/api/documents/${encodeURIComponent(documentId)}/approve`, {
    method: 'PATCH',
  });
  return handleResponse(response);
}

export async function deleteDocument(documentId) {
  const response = await fetch(`${API_BASE_URL}/api/documents/${encodeURIComponent(documentId)}`, {
    method: 'DELETE',
  });
  return handleResponse(response);
}

function inferContentType(fileName) {
  const lower = fileName.toLowerCase();
  if (lower.endsWith('.pdf')) return 'application/pdf';
  if (lower.endsWith('.png')) return 'image/png';
  if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg';
  return 'application/octet-stream';
}
