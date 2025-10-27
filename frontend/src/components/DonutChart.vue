<template>
    <Doughnut v-if="chartData.datasets[0].data.length > 0" :data="chartData" :options="chartOptions" />
    <p v-else>데이터가 없습니다.</p>
  </template>
  
  <script setup>
  import { computed } from 'vue' // ✅ 이거 빠져있어서 에러 발생
  import { Chart as ChartJS, Title, Tooltip, Legend, ArcElement } from 'chart.js'
  import { Doughnut } from 'vue-chartjs'
  
  // Chart.js 플러그인 등록
  ChartJS.register(Title, Tooltip, Legend, ArcElement)
  
  // props 정의 (기본값 포함)
  const props = defineProps({
    labels: {
      type: Array,
      default: () => []
    },
    data: {
      type: Array,
      default: () => []
    }
  })
  
  // 차트 데이터
  const chartData = computed(() => ({
    labels: props.labels,
    datasets: [
      {
        data: props.data,
        backgroundColor: ['#4e73df', '#1cc88a', '#36b9cc', '#f6c23e', '#e74a3b']
      }
    ]
  }))
  
  // 옵션
  const chartOptions = {
    responsive: true,
    plugins: {
      legend: {
        position: 'bottom'
      }
    }
  }
  </script>