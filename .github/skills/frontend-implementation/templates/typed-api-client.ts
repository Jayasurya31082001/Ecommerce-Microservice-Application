import axios, { AxiosError, AxiosInstance } from 'axios';

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  correlationId?: string;
  timestamp?: string;
}

export interface OrderItem {
  productId: string;
  quantity: number;
  unitPrice: number;
}

export interface OrderResponse {
  id: string;
  customerId: string;
  totalPrice: number;
  status: string;
  items: OrderItem[];
  correlationId?: string;
}

export class ApiClient {
  private readonly http: AxiosInstance;

  constructor(baseUrl: string) {
    this.http = axios.create({ baseURL: baseUrl, timeout: 5000 });

    this.http.interceptors.request.use(config => {
      const correlationId = (window as any).__CORRELATION_ID__ || undefined;
      if (correlationId) {
        config.headers = { ...config.headers, 'X-Correlation-ID': correlationId };
      }
      return config;
    });

    this.http.interceptors.response.use(
      r => r,
      (error: AxiosError) => {
        if (error.response && error.response.data) {
          const pd = error.response.data as ProblemDetail;
          return Promise.reject(pd);
        }
        return Promise.reject(error);
      }
    );
  }

  async listOrders(customerId: string): Promise<OrderResponse[]> {
    const res = await this.http.get<{ data: OrderResponse[] }>(`/api/v1/orders`, {
      params: { customerId }
    });
    return res.data.data;
  }
}

