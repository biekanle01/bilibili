import { createBrowserRouter } from 'react-router-dom'
import AdminRouteGuard from '@/components/admin/AdminRouteGuard'
import RootLayout from '@/layouts/RootLayout'
import AdminDanmakuReportDetailPage from '@/pages/admin/AdminDanmakuReportDetailPage'
import AdminDanmakuReportsPage from '@/pages/admin/AdminDanmakuReportsPage'
import AdminUserDetailPage from '@/pages/admin/AdminUserDetailPage'
import AdminUsersPage from '@/pages/admin/AdminUsersPage'
import FavoritesPage from '@/pages/FavoritesPage'
import HistoryPage from '@/pages/HistoryPage'
import HomePage from '@/pages/HomePage'
import LoginPage from '@/pages/LoginPage'
import MySubmissionsPage from '@/pages/MySubmissionsPage'
import NotificationsPage from '@/pages/NotificationsPage'
import NotFoundPage from '@/pages/NotFoundPage'
import ProfilePage from '@/pages/ProfilePage'
import RelationshipListPage from '@/pages/RelationshipListPage'
import SearchPage from '@/pages/SearchPage'
import SpacePage from '@/pages/SpacePage'
import UploadPage from '@/pages/UploadPage'
import UserRelationsPage from '@/pages/UserRelationsPage'
import VideoDetailPage from '@/pages/VideoDetailPage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <RootLayout />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'video/:id', element: <VideoDetailPage /> },
      { path: 'space/:userId', element: <SpacePage /> },
      { path: 'following', element: <UserRelationsPage mode="following" /> },
      { path: 'followers', element: <UserRelationsPage mode="followers" /> },
      { path: 'blocked', element: <RelationshipListPage mode="blocked" /> },
      { path: 'muted', element: <RelationshipListPage mode="muted" /> },
      { path: 'search', element: <SearchPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'profile', element: <ProfilePage /> },
      { path: 'favorites', element: <FavoritesPage /> },
      { path: 'notifications', element: <NotificationsPage /> },
      { path: 'history', element: <HistoryPage /> },
      { path: 'upload', element: <UploadPage /> },
      {
        path: 'admin',
        element: <AdminRouteGuard />,
        children: [
          { path: 'danmaku-reports', element: <AdminDanmakuReportsPage /> },
          { path: 'danmaku-reports/:id', element: <AdminDanmakuReportDetailPage /> },
          { path: 'users', element: <AdminUsersPage /> },
          { path: 'users/:id', element: <AdminUserDetailPage /> },
        ],
      },
      { path: 'submissions', element: <MySubmissionsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])
