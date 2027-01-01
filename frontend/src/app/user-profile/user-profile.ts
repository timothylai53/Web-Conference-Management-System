import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { Router, RouterModule } from '@angular/router';


// 引入 AuthService
import { AuthService, User } from '../services/auth.service';
import { environment } from '../../environments/environment';

@Component({
  selector: 'app-user-profile',
  templateUrl: './user-profile.html',
  styleUrls: ['./user-profile.css'],
  standalone: true,
  imports: [ReactiveFormsModule, RouterModule]
})
export class UserProfileComponent implements OnInit {
  private fb = inject(FormBuilder);
  private http = inject(HttpClient);
  private router = inject(Router);
  private cd = inject(ChangeDetectorRef);
  authService = inject(AuthService);

  // --- 关键修改：显式添加 public 关键字 ---
  // 这将解决 "Private member is not accessible" 错误，让 HTML 能够访问它们
  public profileForm!: FormGroup;
  public currentUser: User | null = null;
  public showSuccess = false;

  ngOnInit(): void {
    const user = localStorage.getItem('currentUser');
    if (user) {
      this.currentUser = JSON.parse(user);
      this.initForm();
    }
  }

  // 修改为 public 方法
  public initForm(): void {
    // 表单初始化逻辑，与 HTML 中的 formControlName 对应
    this.profileForm = this.fb.group({
      first_name: [this.currentUser?.first_name || '', Validators.required],
      last_name: [this.currentUser?.last_name || '', Validators.required],
      email: [this.currentUser?.email || '', [Validators.required, Validators.email]],
      affiliation: [this.currentUser?.affiliation || ''],
      country: [this.currentUser?.country || ''],
      orcid: [this.currentUser?.orcid || '']
    });
  }

  // 修改为 public 方法
  public onUpdate(): void {
    const user = this.currentUser;
    if (this.profileForm.invalid || !user) return;

    // Send only the edited fields; the backend keeps everything else (including the password)
    const updatedData = this.profileForm.value;

    this.http.put<User>(`${environment.apiUrl}/users/${user.user_id}`, updatedData).subscribe({
      next: (res) => {
        // The users endpoint has no role field, so keep the role from the login session
        const savedUser = { ...user, ...res, role: user.role };

        // 1. 通知 AuthService 更新全局状态
        this.authService.updateUser(savedUser);

        // 2. 更新本地视图数据
        this.currentUser = savedUser;

        // 3. 触发成功弹窗
        this.showSuccess = true;
        this.cd.detectChanges(); // 强制刷新视图，确保弹窗立即显示

        // 4. 2.5秒后自动隐藏弹窗
        setTimeout(() => {
          this.showSuccess = false;
          this.cd.detectChanges();
        }, 2500);
      },
      error: (err) => {
        console.error('Update failed', err);
        alert('Update failed: ' + (err.error?.message || 'Check connection'));
      }
    });
  }
}
