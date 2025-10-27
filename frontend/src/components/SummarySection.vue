<template>
    <div class="summary">
      <div>
        <h3>총 매출</h3>
        <p>{{ (totalSales ?? 0).toLocaleString() }} 원</p>
      </div>
      <div>
        <h3>오늘 매출</h3>
        <p>{{ (dailySales ?? 0).toLocaleString() }} 원</p>
      </div>
      <div>
        <h3>오늘 점유율</h3>
        <p>{{ (dailyOccupancy ?? 0).toFixed(1) }}%</p>
      </div>
    </div>
  </template>
  
  <script setup>
  defineProps({
    totalSales: {
      type: Number,
      default: 0
    },
    dailySales: {
      type: Number,
      default: 0
    },
    dailyOccupancy: {
      type: Number,
      default: 0
    }
  })
  </script>