export interface ImportTransaction {
    id: number;
    productId?: number;
    product?: { id: number; name: string };
    quantity: number;
    unitCost: number;
    totalCost?: number;
    supplierName: string;
    invoiceNumber: string;
    notes: string;
    importDate: string;
}