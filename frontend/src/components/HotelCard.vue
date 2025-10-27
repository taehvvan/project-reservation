<template>
    <div class="hotel-card" @click="$emit('click')">
      <h3>{{ hotel.hotelName }}</h3>
      <p>{{ hotel.address }}</p>
      <p>총 매출: {{ (hotel.sales?.total ?? 0).toLocaleString() }} 원</p>
      <p>오늘 매출: {{ (hotel.sales?.daily ?? 0).toLocaleString() }} 원</p>
      <p>오늘 점유율: {{ (hotel.sales?.occupancy ?? 0).toFixed(1) }}%</p>
    </div>
  </template>
  
  <script setup>
  const props = defineProps({
    hotel: {
      type: Object,
      default: () => ({
        hotelName: '',
        address: '',
        sales: {
          total: 0,
          daily: 0,
          occupancy: 0
        }
      })
    }
  })
  </script>
  
  <style scoped>
  .hotel-card {
    border: 1px solid #ddd;
    border-radius: 8px;
    padding: 16px;
    margin-bottom: 12px;
    cursor: pointer;
    transition: 0.2s;
  }
  .hotel-card:hover {
    background-color: #f8f9fa;
  }
  </style>