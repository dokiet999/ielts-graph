import { describe, expect, it } from 'vitest'
import { act, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { RequireAuth } from '@/features/auth/guards'
import { useAuthStore } from '@/stores/auth'

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/login" element={<p>Trang đăng nhập</p>} />
        <Route element={<RequireAuth />}>
          <Route path="/" element={<p>Trang chủ học viên</p>} />
          <Route path="/courses" element={<p>Khóa học</p>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  )
}

describe('LandingPage', () => {
  it('is the first screen of a visitor who is not logged in', () => {
    renderAt('/')

    expect(
      screen.getByRole('heading', { level: 1, name: /Luyện thi IELTS thông minh/ }),
    ).toBeInTheDocument()
    expect(screen.queryByText('Trang chủ học viên')).not.toBeInTheDocument()
    // the menu jumps to the four parts of the page
    const nav = screen.getByRole('navigation', { name: 'Các phần của trang' })
    for (const [name, id] of [
      ['Giới thiệu', 'gioi-thieu'],
      ['Lý do phát triển', 'ly-do'],
      ['Tính năng', 'tinh-nang'],
      ['Giá trị mang lại', 'gia-tri'],
    ]) {
      expect(nav.querySelector(`a[href="#${id}"]`)).toHaveTextContent(name)
      expect(document.getElementById(id)).not.toBeNull()
    }
  })

  it('leads to the login and register pages', () => {
    renderAt('/')

    expect(screen.getByRole('link', { name: /Học viên đăng nhập/ })).toHaveAttribute(
      'href',
      '/login',
    )
    for (const link of screen.getAllByRole('link', { name: 'Tạo tài khoản' })) {
      expect(link).toHaveAttribute('href', '/register')
    }
  })

  it('other pages still ask a visitor to log in', () => {
    renderAt('/courses')

    expect(screen.getByText('Trang đăng nhập')).toBeInTheDocument()
  })

  it('a logged-in learner gets the learner home page', () => {
    useAuthStore.setState({ token: 't' })
    try {
      renderAt('/')

      expect(screen.getByText('Trang chủ học viên')).toBeInTheDocument()
      expect(
        screen.queryByRole('heading', { name: /Luyện thi IELTS thông minh/ }),
      ).not.toBeInTheDocument()
    } finally {
      act(() => useAuthStore.setState({ token: null, user: null }))
    }
  })
})
