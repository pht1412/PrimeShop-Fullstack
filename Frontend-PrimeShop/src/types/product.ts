export interface ProductCardType {
  slug: string;
  name: string;
  brand: string;
  price: number;
  discountPrice?: number;
  isDiscounted?: boolean;
  discountPercent?: number;
  imageUrl?: string;
  sold?: number;
}

export interface Product {
  id: string;
  slug?: string;
  name: string;
  price: number;
  originalPrice?: number;
  discount?: number;
  discountPrice?: number;
  isDiscounted?: boolean;
  discountPercent?: number;
  image?: string;
  imageUrl?: string | string[];
  imageUrls?: string[];
  images?: string[];
  description?: string;
  category?: string;
  brand?: string;
  screenType?: string;
  screenSize?: string;
  storageOptions?: string[];
  rating?: number;
  stock?: number;
  sold?: number;
  specs?: ProductSpec[];
  seller?: SellerProfile;
}

export interface ProductFilter {
  category?: string;
  brand?: string;
  minPrice?: number;
  maxPrice?: number;
}

export interface ProductSpec {
  name: string;
  value: string;
}

export type ProductSpecs = ProductSpec;

export interface SellerProfile {
  id: string;
  shopName: string;
  identityCard: string;
  phone: string;
  description: string;
  status: string;
}
