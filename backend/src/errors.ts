export class HttpError extends Error {
  constructor(
    public statusCode: number,
    public code: string,
    message: string,
    public details?: unknown,
  ) {
    super(message);
  }
}

export function assertFound<T>(value: T | null | undefined, code: string, message: string): T {
  if (value === null || value === undefined) throw new HttpError(404, code, message);
  return value;
}
